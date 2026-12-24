package com.hundun.server.auth;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.hundun.server.auth.dto.AuthResponse;
import com.hundun.server.auth.dto.EmailCodeLoginRequest;
import com.hundun.server.auth.dto.EmailLoginRequest;
import com.hundun.server.auth.dto.PhoneLoginRequest;
import com.hundun.server.auth.dto.RegisterRequest;
import com.hundun.server.auth.dto.UsernameLoginRequest;
import com.hundun.server.common.BusinessException;
import com.hundun.server.common.ErrorCode;
import com.hundun.server.common.RateLimiter;
import com.hundun.server.common.RedisKeys;
import com.hundun.server.service.ServiceCatalogService;
import com.hundun.server.user.Identity;
import com.hundun.server.user.IdentityMapper;
import com.hundun.server.user.IdentityType;
import com.hundun.server.user.PhoneNumber;
import com.hundun.server.user.User;
import com.hundun.server.user.UserMapper;
import com.hundun.server.user.dto.UserResponse;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

/**
 * 注册与登录（IMPLEMENTATION §4/§7）。
 * 口令只存 BCrypt（rounds=12）哈希；登录失败一律 401，不区分「用户不存在」与「密码错」。
 */
@Service
public class AuthService {

    static final int LOGIN_LIMIT = 10;
    static final int LOGIN_WINDOW_SECONDS = 60;
    static final int REGISTER_IP_LIMIT = 5;
    static final int REGISTER_IP_WINDOW_SECONDS = 60;
    static final int REGISTER_ACCOUNT_LIMIT = 3;
    static final int REGISTER_ACCOUNT_WINDOW_SECONDS = 3600;

    private final UserMapper userMapper;
    private final IdentityMapper identityMapper;
    private final InviteCodeMapper inviteCodeMapper;
    private final InviteUseMapper inviteUseMapper;
    private final SessionService sessionService;
    private final EmailCodeService emailCodeService;
    private final RateLimiter rateLimiter;
    private final PasswordEncoder passwordEncoder;
    private final ServiceCatalogService serviceCatalog;
    private final String dummyPasswordHash;

    public AuthService(UserMapper userMapper,
                       IdentityMapper identityMapper,
                       InviteCodeMapper inviteCodeMapper,
                       InviteUseMapper inviteUseMapper,
                       SessionService sessionService,
                       EmailCodeService emailCodeService,
                       RateLimiter rateLimiter,
                       PasswordEncoder passwordEncoder,
                       ServiceCatalogService serviceCatalog) {
        this.userMapper = userMapper;
        this.identityMapper = identityMapper;
        this.inviteCodeMapper = inviteCodeMapper;
        this.inviteUseMapper = inviteUseMapper;
        this.sessionService = sessionService;
        this.emailCodeService = emailCodeService;
        this.rateLimiter = rateLimiter;
        this.passwordEncoder = passwordEncoder;
        this.serviceCatalog = serviceCatalog;
        this.dummyPasswordHash = passwordEncoder.encode(UUID.randomUUID().toString());
    }

    /**
     * 注册。无邀请码 → 仅 GUEST；有邀请码 → 按预设身份写入并原子占用一次额度。
     * 邀请码无效 / 过期 / 用尽 → 409，用户可改无码注册（前端负责引导）。
     */
    @Transactional
    public AuthResponse register(RegisterRequest request, String clientIp) {
        String username = request.username().trim();
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        String inviteCode = request.inviteCode() == null ? "" : request.inviteCode().trim();
        String phone = PhoneNumber.normalize(request.phone());

        checkRegistrationRate(clientIp, email);
        if (userMapper.selectCount(new LambdaQueryWrapper<User>().eq(User::getUsername, username)) > 0) {
            throw new BusinessException(ErrorCode.CONFLICT, "用户名、邮箱或手机号已被占用");
        }
        if (userMapper.selectCount(new LambdaQueryWrapper<User>().eq(User::getEmail, email)) > 0) {
            throw new BusinessException(ErrorCode.CONFLICT, "用户名、邮箱或手机号已被占用");
        }
        if (phone != null && userMapper.selectCount(new LambdaQueryWrapper<User>().eq(User::getPhone, phone)) > 0) {
            throw new BusinessException(ErrorCode.CONFLICT, "用户名、邮箱或手机号已被占用");
        }

        List<IdentityType> identityTypes = inviteCode.isEmpty()
                ? List.of(IdentityType.GUEST)
                : List.of();
        Long inviteId = null;
        if (!inviteCode.isEmpty()) {
            InviteClaim claim = claimInviteCode(inviteCode);
            identityTypes = claim.identityTypes();
            inviteId = claim.inviteId();
        }

        User user = new User();
        user.setUsername(username);
        user.setEmail(email);
        user.setPhone(phone);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setStatus(1);
        try {
            userMapper.insert(user);
        } catch (DuplicateKeyException ex) {
            // 并发注册撞上唯一索引
            throw new BusinessException(ErrorCode.CONFLICT, "用户名、邮箱或手机号已被占用");
        }

        for (IdentityType type : identityTypes) {
            Identity identity = new Identity();
            identity.setUserId(user.getId());
            identity.setType(type.name());
            identityMapper.insert(identity);
        }

        serviceCatalog.initializeGrants(user.getId(), identityTypes);

        if (inviteId != null) {
            InviteUse inviteUse = new InviteUse();
            inviteUse.setInviteId(inviteId);
            inviteUse.setUserId(user.getId());
            inviteUseMapper.insert(inviteUse);
        }

        return issueFor(user, identityTypes.stream().map(IdentityType::name).toList());
    }

    /** 用户名 + 密码登录。 */
    @Transactional
    public AuthResponse loginByUsername(UsernameLoginRequest request, String clientIp) {
        String username = request.username().trim();
        checkLoginRate(clientIp, username);
        User user = userMapper.selectOne(new LambdaQueryWrapper<User>().eq(User::getUsername, username));
        return authenticate(user, request.password());
    }

    /** 手机号 + 密码登录。手机号只是账号标识，不发短信。 */
    @Transactional
    public AuthResponse loginByPhone(PhoneLoginRequest request, String clientIp) {
        String phone = PhoneNumber.normalize(request.phone());
        if (phone == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "请填写正确的手机号");
        }
        checkLoginRate(clientIp, phone);
        User user = userMapper.selectOne(new LambdaQueryWrapper<User>().eq(User::getPhone, phone));
        return authenticate(user, request.password());
    }

    /** 邮箱 + 密码登录。 */
    @Transactional
    public AuthResponse loginByEmail(EmailLoginRequest request, String clientIp) {
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        checkLoginRate(clientIp, email);
        User user = userMapper.selectOne(new LambdaQueryWrapper<User>().eq(User::getEmail, email));
        return authenticate(user, request.password());
    }

    /** 邮箱验证码登录（已注册邮箱 + 有效验证码）。 */
    @Transactional
    public AuthResponse loginByEmailCode(EmailCodeLoginRequest request, String clientIp) {
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        checkLoginRate(clientIp, email);
        User user = userMapper.selectOne(new LambdaQueryWrapper<User>().eq(User::getEmail, email));
        try {
            emailCodeService.verifyCode(email, request.code());
        } catch (BusinessException ex) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED, "邮箱或验证码无效");
        }
        if (user == null) throw new BusinessException(ErrorCode.UNAUTHORIZED, "邮箱或验证码无效");
        return issueFor(lockUnchangedAccount(user));
    }

    /** 登出：删 Redis 会话，票据立即失效。 */
    public void logout(long userId, String token) {
        sessionService.revoke(userId, token);
    }

    private AuthResponse authenticate(User user, String rawPassword) {
        // 不区分「用户不存在」与「密码错误」，避免账号枚举
        String passwordHash = user == null ? dummyPasswordHash : user.getPasswordHash();
        boolean matches = passwordEncoder.matches(rawPassword, passwordHash);
        if (user == null || !matches) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED, "账号或密码不对");
        }
        return issueFor(lockUnchangedAccount(user));
    }

    private User lockUnchangedAccount(User original) {
        User current = userMapper.lockById(original.getId());
        if (current == null || !Objects.equals(original.getPasswordHash(), current.getPasswordHash())
                || !Objects.equals(original.getUsername(), current.getUsername())
                || !Objects.equals(original.getEmail(), current.getEmail())
                || !Objects.equals(original.getPhone(), current.getPhone())) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED, "账号信息已变更，请重新登录");
        }
        checkUsable(current);
        return current;
    }

    private void checkUsable(User user) {
        if (user.getStatus() == null || user.getStatus() != 1) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "账号已被禁用");
        }
    }

    private AuthResponse issueFor(User user) {
        return issueFor(user, identityTypesOf(user.getId()));
    }

    private AuthResponse issueFor(User user, List<String> identities) {
        userMapper.recordLogin(user.getId());
        String token = sessionService.issue(user);
        return new AuthResponse(token, UserResponse.of(user, identities));
    }

    private List<String> identityTypesOf(long userId) {
        return identityMapper.selectList(new LambdaQueryWrapper<Identity>().eq(Identity::getUserId, userId))
                .stream()
                .map(Identity::getType)
                .toList();
    }

    /** 邀请码占用结果：额度已原子扣减，调用方负责落 invite_uses。 */
    private record InviteClaim(Long inviteId, List<IdentityType> identityTypes) {
    }

    /**
     * 校验并占用邀请码额度。
     * 先做可读性预检，再用原子 UPDATE 扣减，保证 max_uses 不被并发超用。
     */
    private InviteClaim claimInviteCode(String inviteCode) {
        InviteCode invite = inviteCodeMapper.selectOne(
                new LambdaQueryWrapper<InviteCode>().eq(InviteCode::getCode, inviteCode));
        if (invite == null) {
            throw new BusinessException(ErrorCode.CONFLICT, "邀请码无效");
        }
        if (invite.getExpiresAt() != null && invite.getExpiresAt().isBefore(LocalDateTime.now())) {
            throw new BusinessException(ErrorCode.CONFLICT, "邀请码已过期");
        }
        if (invite.getUsedCount() != null && invite.getMaxUses() != null
                && invite.getUsedCount() >= invite.getMaxUses()) {
            throw new BusinessException(ErrorCode.CONFLICT, "邀请码已用尽");
        }

        List<IdentityType> identityTypes = IdentityType.parsePreset(invite.getPresetIdentities());

        if (inviteCodeMapper.claim(invite.getId()) == 0) {
            throw new BusinessException(ErrorCode.CONFLICT, "邀请码已用尽");
        }
        return new InviteClaim(invite.getId(), identityTypes);
    }

    private void checkLoginRate(String clientIp, String account) {
        if (!rateLimiter.tryAcquire(RedisKeys.rateLimit("login", "ip", clientIp), LOGIN_LIMIT, LOGIN_WINDOW_SECONDS)
                || !rateLimiter.tryAcquire(RedisKeys.rateLimit("login", "acct", account), LOGIN_LIMIT, LOGIN_WINDOW_SECONDS)) {
            throw new BusinessException(ErrorCode.TOO_MANY_REQUESTS, "尝试太频繁，请稍后再试");
        }
    }

    private void checkRegistrationRate(String clientIp, String email) {
        if (!rateLimiter.tryAcquire(
                RedisKeys.rateLimit("register", "ip", clientIp),
                REGISTER_IP_LIMIT,
                REGISTER_IP_WINDOW_SECONDS)
                || !rateLimiter.tryAcquire(
                RedisKeys.rateLimit("register", "acct", email),
                REGISTER_ACCOUNT_LIMIT,
                REGISTER_ACCOUNT_WINDOW_SECONDS)) {
            throw new BusinessException(ErrorCode.TOO_MANY_REQUESTS, "注册尝试过于频繁，请稍后再试");
        }
    }
}
