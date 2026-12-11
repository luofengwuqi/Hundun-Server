package com.hundun.server.admin;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.hundun.server.admin.dto.AdminLogView;
import com.hundun.server.admin.dto.AdminUserView;
import com.hundun.server.admin.dto.InviteCodeCreateRequest;
import com.hundun.server.admin.dto.InviteCodeView;
import com.hundun.server.admin.dto.PageResult;
import com.hundun.server.admin.dto.ServiceGrantRequest;
import com.hundun.server.admin.dto.ServiceOption;
import com.hundun.server.auth.InviteCode;
import com.hundun.server.auth.InviteCodeMapper;
import com.hundun.server.common.BusinessException;
import com.hundun.server.common.CurrentUser;
import com.hundun.server.common.ErrorCode;
import com.hundun.server.service.ServiceGrant;
import com.hundun.server.service.ServiceGrantMapper;
import com.hundun.server.service.ServiceMapper;
import com.hundun.server.user.Identity;
import com.hundun.server.user.IdentityMapper;
import com.hundun.server.user.IdentityType;
import com.hundun.server.user.User;
import com.hundun.server.user.UserMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

/**
 * 管理端业务：用户与身份、单服务授权、邀请码、管理日志。
 * 每个写操作都会落一条 admin_logs；日志与业务在同一事务里，写不进就整体回滚。
 */
@Service
public class AdminService {

    private static final int MAX_PAGE_SIZE = 100;
    private static final int MAX_INVITE_USES = 100;
    private static final String CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"; // 去掉 I/O/0/1
    private static final int CODE_LENGTH = 8;

    private final UserMapper userMapper;
    private final IdentityMapper identityMapper;
    private final ServiceMapper serviceMapper;
    private final ServiceGrantMapper grantMapper;
    private final InviteCodeMapper inviteCodeMapper;
    private final AdminLogMapper adminLogMapper;
    private final AdminLogWriter logWriter;
    private final SecureRandom random = new SecureRandom();

    public AdminService(UserMapper userMapper,
                        IdentityMapper identityMapper,
                        ServiceMapper serviceMapper,
                        ServiceGrantMapper grantMapper,
                        InviteCodeMapper inviteCodeMapper,
                        AdminLogMapper adminLogMapper,
                        AdminLogWriter logWriter) {
        this.userMapper = userMapper;
        this.identityMapper = identityMapper;
        this.serviceMapper = serviceMapper;
        this.grantMapper = grantMapper;
        this.inviteCodeMapper = inviteCodeMapper;
        this.adminLogMapper = adminLogMapper;
        this.logWriter = logWriter;
    }

    /* ---------- 用户 ---------- */

    public PageResult<AdminUserView> listUsers(int page, int size, String keyword) {
        Window w = window(page, size);

        LambdaQueryWrapper<User> query = new LambdaQueryWrapper<>();
        if (keyword != null && !keyword.isBlank()) {
            String k = keyword.trim();
            query.and(q -> q.like(User::getUsername, k).or().like(User::getEmail, k));
        }
        long total = userMapper.selectCount(query);
        query.orderByDesc(User::getId).last("LIMIT " + w.size() + " OFFSET " + w.offset());

        List<User> users = userMapper.selectList(query);
        Map<Long, List<String>> identityMap = identitiesOf(users);
        List<AdminUserView> views = users.stream()
                .map(u -> new AdminUserView(
                        u.getId(),
                        u.getUsername(),
                        u.getEmail(),
                        u.getPhone(),
                        u.getStatus() == null ? 1 : u.getStatus(),
                        identityMap.getOrDefault(u.getId(), List.of()),
                        u.getCreatedAt()))
                .toList();
        return new PageResult<>(views, total, w.page(), w.size());
    }

    public com.hundun.server.admin.dto.AdminUserDetail userDetail(long userId) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "用户不存在");
        }
        List<String> identities = currentIdentities(userId);
        List<com.hundun.server.admin.dto.AdminUserDetail.GrantView> grants =
                grantMapper.selectList(new LambdaQueryWrapper<ServiceGrant>()
                                .eq(ServiceGrant::getUserId, userId))
                        .stream()
                        .map(g -> new com.hundun.server.admin.dto.AdminUserDetail.GrantView(
                                g.getServiceId(), g.getAllow() == null ? 1 : g.getAllow()))
                        .toList();
        return new com.hundun.server.admin.dto.AdminUserDetail(
                new AdminUserView(user.getId(), user.getUsername(), user.getEmail(), user.getPhone(),
                        user.getStatus() == null ? 1 : user.getStatus(), identities, user.getCreatedAt()),
                grants);
    }

    @Transactional
    public List<String> setIdentities(CurrentUser.Context actor, long userId, List<String> raw, String ip) {
        List<IdentityType> types = parseIdentities(raw);
        if (types.isEmpty()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "至少保留一个身份");
        }

        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "用户不存在");
        }
        if (actor.id() == userId && !types.contains(IdentityType.ADMIN)) {
            // 防自锁：允许改别人，但不许把自己最后一个 ADMIN 摘掉
            throw new BusinessException(ErrorCode.CONFLICT, "不能移除自己的管理员身份");
        }

        List<String> before = currentIdentities(userId);
        List<String> after = types.stream().map(Enum::name).toList();

        identityMapper.delete(new LambdaQueryWrapper<Identity>().eq(Identity::getUserId, userId));
        for (IdentityType type : types) {
            Identity row = new Identity();
            row.setUserId(userId);
            row.setType(type.name());
            identityMapper.insert(row);
        }

        writeLog(actor, "USER_IDENTITIES", user.getUsername(),
                join(before) + " → " + join(after), ip);
        return after;
    }

    /* ---------- 服务与授权 ---------- */

    public List<ServiceOption> services() {
        return serviceMapper.selectList(
                        new LambdaQueryWrapper<com.hundun.server.service.Service>().orderByAsc(com.hundun.server.service.Service::getSortOrder))
                .stream()
                .map(s -> new ServiceOption(s.getId(), s.getCode(), s.getCategory(), s.getName(), s.getStatus()))
                .toList();
    }

    @Transactional
    public void setServiceGrant(CurrentUser.Context actor, long userId, ServiceGrantRequest request, String ip) {
        Long serviceId = request.serviceId();
        Boolean allow = request.allow();
        if (serviceId == null || allow == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "serviceId 与 allow 都不能为空");
        }

        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "用户不存在");
        }
        com.hundun.server.service.Service target = serviceMapper.selectById(serviceId);
        if (target == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "服务不存在");
        }

        ServiceGrant existing = grantMapper.selectOne(new LambdaQueryWrapper<ServiceGrant>()
                .eq(ServiceGrant::getUserId, userId)
                .eq(ServiceGrant::getServiceId, serviceId));
        if (existing == null) {
            ServiceGrant grant = new ServiceGrant();
            grant.setUserId(userId);
            grant.setServiceId(serviceId);
            grant.setAllow(allow ? 1 : 0);
            grantMapper.insert(grant);
        } else {
            existing.setAllow(allow ? 1 : 0);
            grantMapper.updateById(existing);
        }

        writeLog(actor, "SERVICE_GRANT", user.getUsername(),
                target.getName() + (allow ? " 单独开通" : " 单独关闭"), ip);
    }

    /* ---------- 邀请码 ---------- */

    public PageResult<InviteCodeView> listInviteCodes(int page, int size) {
        Window w = window(page, size);
        long total = inviteCodeMapper.selectCount(null);
        List<InviteCode> rows = inviteCodeMapper.selectList(new LambdaQueryWrapper<InviteCode>()
                .orderByDesc(InviteCode::getId)
                .last("LIMIT " + w.size() + " OFFSET " + w.offset()));
        List<InviteCodeView> views = rows.stream()
                .map(c -> new InviteCodeView(
                        c.getId(),
                        c.getCode(),
                        c.getPresetIdentities(),
                        c.getMaxUses() == null ? 1 : c.getMaxUses(),
                        c.getUsedCount() == null ? 0 : c.getUsedCount(),
                        c.getExpiresAt(),
                        c.getCreatedBy(),
                        c.getCreatedAt()))
                .toList();
        return new PageResult<>(views, total, w.page(), w.size());
    }

    @Transactional
    public InviteCodeView createInviteCode(CurrentUser.Context actor, InviteCodeCreateRequest request, String ip) {
        List<IdentityType> presets = parseIdentities(request.presetIdentities());
        if (presets.isEmpty()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "邀请码至少要预设一个身份");
        }
        if (presets.contains(IdentityType.ADMIN)) {
            // 与管理口径一致：管理员只能被直接授予，不能靠发码扩散
            throw new BusinessException(ErrorCode.BAD_REQUEST, "邀请码不能预设管理员身份");
        }

        int maxUses = request.maxUses() == null ? 1 : request.maxUses();
        if (maxUses < 1 || maxUses > MAX_INVITE_USES) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "可用次数需在 1–" + MAX_INVITE_USES + " 之间");
        }
        LocalDateTime expiresAt = request.expiresAt();
        if (expiresAt != null && expiresAt.isBefore(LocalDateTime.now())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "过期时间必须晚于现在");
        }

        String presetText = join(presets.stream().map(Enum::name).toList());
        InviteCode invite = new InviteCode();
        invite.setCode(nextCode());
        invite.setPresetIdentities(presetText);
        invite.setMaxUses(maxUses);
        invite.setUsedCount(0);
        invite.setExpiresAt(expiresAt);
        invite.setCreatedBy(actor.id());
        inviteCodeMapper.insert(invite);

        writeLog(actor, "INVITE_CREATE", invite.getCode(),
                "预设 " + presetText + " · 可用 " + maxUses + " 次"
                        + (expiresAt == null ? " · 永久" : " · 至 " + expiresAt.toLocalDate()), ip);

        return new InviteCodeView(invite.getId(), invite.getCode(), presetText, maxUses, 0,
                expiresAt, actor.id(), invite.getCreatedAt());
    }

    /* ---------- 管理日志 ---------- */

    public PageResult<AdminLogView> listLogs(int page, int size, String action) {
        Window w = window(page, size);
        LambdaQueryWrapper<AdminLog> query = new LambdaQueryWrapper<>();
        if (action != null && !action.isBlank()) {
            query.eq(AdminLog::getAction, action.trim());
        }
        long total = adminLogMapper.selectCount(query);
        query.orderByDesc(AdminLog::getId).last("LIMIT " + w.size() + " OFFSET " + w.offset());
        List<AdminLogView> views = adminLogMapper.selectList(query).stream()
                .map(l -> new AdminLogView(
                        l.getId(),
                        l.getActorName(),
                        l.getAction(),
                        l.getTarget(),
                        l.getDetail(),
                        l.getIp(),
                        l.getOk() == null ? 1 : l.getOk(),
                        l.getCreatedAt()))
                .toList();
        return new PageResult<>(views, total, w.page(), w.size());
    }

    /* ---------- 内部 ---------- */

    private void writeLog(CurrentUser.Context actor, String action, String target, String detail, String ip) {
        logWriter.write(actor, action, target, detail, ip);
    }

    private List<String> currentIdentities(long userId) {
        return identityMapper.selectList(new LambdaQueryWrapper<Identity>().eq(Identity::getUserId, userId))
                .stream()
                .map(Identity::getType)
                .sorted(Comparator.comparingInt(t -> IdentityType.fromNameOrNull(t) == null
                        ? Integer.MAX_VALUE
                        : IdentityType.fromNameOrNull(t).ordinal()))
                .toList();
    }

    private Map<Long, List<String>> identitiesOf(List<User> users) {
        if (users.isEmpty()) {
            return Map.of();
        }
        List<Long> ids = users.stream().map(User::getId).toList();
        List<Identity> rows = identityMapper.selectList(
                new LambdaQueryWrapper<Identity>().in(Identity::getUserId, ids));

        Map<Long, List<String>> grouped = new HashMap<>();
        for (Identity row : rows) {
            grouped.computeIfAbsent(row.getUserId(), k -> new ArrayList<>()).add(row.getType());
        }
        Map<Long, List<String>> ordered = new LinkedHashMap<>();
        grouped.forEach((id, list) -> {
            list.sort(Comparator.comparingInt(t -> IdentityType.fromNameOrNull(t) == null
                    ? Integer.MAX_VALUE
                    : IdentityType.fromNameOrNull(t).ordinal()));
            ordered.put(id, List.copyOf(list));
        });
        return ordered;
    }

    private List<IdentityType> parseIdentities(List<String> raw) {
        if (raw == null) {
            return List.of();
        }
        TreeSet<IdentityType> set = new TreeSet<>(Comparator.comparingInt(Enum::ordinal));
        for (String value : raw) {
            IdentityType type = IdentityType.fromNameOrNull(value);
            if (type == null) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "未知身份：" + value);
            }
            set.add(type);
        }
        return List.copyOf(set);
    }

    private String nextCode() {
        for (int attempt = 0; attempt < 5; attempt++) {
            StringBuilder sb = new StringBuilder(CODE_LENGTH);
            for (int i = 0; i < CODE_LENGTH; i++) {
                sb.append(CODE_ALPHABET.charAt(random.nextInt(CODE_ALPHABET.length())));
            }
            String code = sb.toString();
            if (inviteCodeMapper.selectCount(new LambdaQueryWrapper<InviteCode>()
                    .eq(InviteCode::getCode, code)) == 0) {
                return code;
            }
        }
        throw new BusinessException(ErrorCode.INTERNAL_ERROR, "邀请码生成失败，请重试");
    }

    private String join(List<String> values) {
        return values == null || values.isEmpty() ? "（无）" : String.join(",", values);
    }

    private Window window(int page, int size) {
        int p = Math.max(1, page);
        int s = Math.min(MAX_PAGE_SIZE, Math.max(1, size));
        return new Window(p, s, (p - 1) * s);
    }

    private record Window(int page, int size, int offset) {
    }
}
