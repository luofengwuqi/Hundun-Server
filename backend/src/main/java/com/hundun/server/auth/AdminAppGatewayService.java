package com.hundun.server.auth;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.hundun.server.common.AppProperties;
import com.hundun.server.common.BusinessException;
import com.hundun.server.common.ErrorCode;
import com.hundun.server.common.RedisKeys;
import com.hundun.server.user.Identity;
import com.hundun.server.user.IdentityMapper;
import com.hundun.server.user.User;
import com.hundun.server.user.UserMapper;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;

/**
 * 管理应用子路径网关的会话交换与逐请求校验。
 *
 * <p>本站前端把 Bearer JWT 放在 localStorage，浏览器导航、静态资源和 WebSocket 不会携带它。
 * 管理端用现有 Bearer 会话换取一个随机的 HttpOnly Cookie；Cookie 只在 /admin/apps 路径发送，
 * 并且绑定到当前最新持有会话的 JWT 哈希。Nginx auth_request 每次请求都回来查 Redis、查用户状态、
 * 查数据库身份，只有当前仍为 ADMIN 的账号才放行。</p>
 */
@Service
public class AdminAppGatewayService {

    public static final String COOKIE_NAME = "HUNDUN_ADMIN_APP";
    public static final String COOKIE_PATH = "/admin/apps";

    private static final SecureRandom RANDOM = new SecureRandom();

    private final StringRedisTemplate redis;
    private final SessionService sessionService;
    private final UserMapper userMapper;
    private final IdentityMapper identityMapper;
    private final AppProperties properties;
    private final Duration idleTimeout;

    public AdminAppGatewayService(StringRedisTemplate redis,
                                  SessionService sessionService,
                                  UserMapper userMapper,
                                  IdentityMapper identityMapper,
                                  AppProperties properties) {
        this.redis = redis;
        this.sessionService = sessionService;
        this.userMapper = userMapper;
        this.identityMapper = identityMapper;
        this.properties = properties;
        this.idleTimeout = Duration.ofMinutes(properties.getSession().getAdminAppIdleMinutes());
    }

    /**
     * 仅管理员可调用：把当前 Bearer 会话交换为管理应用 Cookie。
     * Cookie 值随机且不落库；Redis 只保存它与当前主会话的绑定关系。
     */
    public String issue(long expectedUserId, String bearerToken) {
        if (bearerToken == null || bearerToken.isBlank()) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }
        long userId = verifyBearer(bearerToken);
        if (userId != expectedUserId) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }
        String activeToken = redis.opsForValue().get(RedisKeys.token(userId));
        if (activeToken == null || !constantTimeEquals(activeToken, bearerToken)) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }

        String cookieValue = randomToken();
        String binding = userId + ":" + sha256(bearerToken);
        redis.opsForValue().set(keyFor(cookieValue), binding, idleTimeout);
        return cookieValue;
    }

    /**
     * Nginx auth_request 与接口鉴权共用入口。
     * 优先接受 Bearer（便于 API 客户端）；浏览器请求只带 Cookie，则校验 Cookie 绑定。
     */
    public void requireAdminAccess(String cookieValue, String bearerToken) {
        long userId;
        String gatewayKey = null;

        if (bearerToken != null && !bearerToken.isBlank()) {
            userId = verifyBearer(bearerToken);
        } else if (cookieValue != null && !cookieValue.isBlank()) {
            gatewayKey = keyFor(cookieValue);
            userId = verifyCookie(gatewayKey);
        } else {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }

        User user = userMapper.selectById(userId);
        if (user == null) {
            revokeGateway(gatewayKey);
            sessionService.revoke(userId);
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }
        if (user.getStatus() == null || user.getStatus() != 1) {
            revokeGateway(gatewayKey);
            sessionService.revoke(userId);
            throw new BusinessException(ErrorCode.FORBIDDEN, "账号已被禁用");
        }

        List<String> identities = identityMapper
                .selectList(new LambdaQueryWrapper<Identity>().eq(Identity::getUserId, userId))
                .stream()
                .map(Identity::getType)
                .toList();
        if (!identities.contains("ADMIN")) {
            revokeGateway(gatewayKey);
            throw new BusinessException(ErrorCode.FORBIDDEN, "需要管理员身份");
        }
    }

    public boolean cookieSecure() {
        return properties.getOrigin() != null
                && properties.getOrigin().trim().toLowerCase().startsWith("https://");
    }

    public static String readCookie(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return null;
        }
        for (Cookie cookie : cookies) {
            if (COOKIE_NAME.equals(cookie.getName()) && cookie.getValue() != null
                    && !cookie.getValue().isBlank()) {
                return cookie.getValue();
            }
        }
        return null;
    }

    private long verifyBearer(String bearerToken) {
        try {
            return sessionService.verify(bearerToken);
        } catch (JwtException | IllegalArgumentException | BusinessException ex) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }
    }

    private long verifyCookie(String gatewayKey) {
        String binding = redis.opsForValue().get(gatewayKey);
        if (binding == null) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }
        int separator = binding.indexOf(':');
        if (separator <= 0 || separator == binding.length() - 1) {
            revokeGateway(gatewayKey);
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }

        long userId;
        try {
            userId = Long.parseLong(binding.substring(0, separator));
        } catch (NumberFormatException ex) {
            revokeGateway(gatewayKey);
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }
        String tokenHash = binding.substring(separator + 1);
        String activeToken = redis.opsForValue().get(RedisKeys.token(userId));
        if (activeToken == null || !constantTimeEquals(sha256(activeToken), tokenHash)) {
            revokeGateway(gatewayKey);
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }

        long verifiedUserId;
        try {
            verifiedUserId = sessionService.verify(activeToken);
        } catch (JwtException | IllegalArgumentException | BusinessException ex) {
            revokeGateway(gatewayKey);
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }
        if (verifiedUserId != userId) {
            revokeGateway(gatewayKey);
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }

        redis.expire(gatewayKey, idleTimeout);
        return userId;
    }

    private void revokeGateway(String gatewayKey) {
        if (gatewayKey != null) {
            redis.delete(gatewayKey);
        }
    }

    private static String keyFor(String cookieValue) {
        return RedisKeys.adminAppGateway(sha256(cookieValue));
    }

    private static String randomToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static String sha256(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 不可用", ex);
        }
    }

    private static boolean constantTimeEquals(String left, String right) {
        return MessageDigest.isEqual(left.getBytes(StandardCharsets.UTF_8), right.getBytes(StandardCharsets.UTF_8));
    }
}
