package com.hundun.server.auth;

import com.hundun.server.common.AppProperties;
import com.hundun.server.common.BusinessException;
import com.hundun.server.common.CurrentUser;
import com.hundun.server.common.ErrorCode;
import com.hundun.server.common.RedisKeys;
import com.hundun.server.service.ServiceEntryService;
import com.hundun.server.service.ServiceEntryType;
import com.hundun.server.user.IdentityMapper;
import com.hundun.server.user.UserMapper;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.time.Duration;
import java.util.regex.Pattern;

@Service
public class MagpieSsoService {

    public static final String SERVICE_CODE = "A7";
    static final String COOKIE_NAME = "HUNDUN_MAGPIE";
    static final Duration SESSION_LIFETIME = Duration.ofMinutes(30);

    private static final Duration LAUNCH_LIFETIME = Duration.ofSeconds(45);
    private static final Pattern HANDLE = Pattern.compile("[A-Za-z0-9_-]{43}");

    private final StringRedisTemplate redis;
    private final SessionService sessions;
    private final UserMapper users;
    private final IdentityMapper identities;
    private final ServiceEntryService entries;
    private final URI origin;

    public MagpieSsoService(StringRedisTemplate redis, SessionService sessions, UserMapper users,
                            IdentityMapper identities, @Lazy ServiceEntryService entries, AppProperties properties) {
        this.redis = redis;
        this.sessions = sessions;
        this.users = users;
        this.identities = identities;
        this.entries = entries;
        String configured = properties.getMagpieSso().getOrigin();
        if (configured == null || configured.isBlank()) {
            origin = null;
        } else {
            URI uri = URI.create(configured.trim());
            if (!"https".equals(uri.getScheme()) || uri.getHost() == null || uri.getUserInfo() != null
                    || uri.getRawQuery() != null || uri.getRawFragment() != null
                    || !(uri.getRawPath().isEmpty() || "/".equals(uri.getRawPath()))) {
                throw new IllegalArgumentException("Invalid Magpie SSO origin");
            }
            origin = URI.create("https://" + uri.getRawAuthority()).normalize();
        }
    }

    public boolean isTarget(String code, String url) {
        if (origin == null || !SERVICE_CODE.equals(code) || url == null) return false;
        URI destination = URI.create(url);
        int port = destination.getPort() == -1 ? 443 : destination.getPort();
        return "https".equalsIgnoreCase(destination.getScheme())
                && origin.getHost().equalsIgnoreCase(destination.getHost()) && port == 443;
    }

    public String browserOrigin() {
        return origin == null ? null : origin.toString();
    }

    public String redeemUrl() {
        if (origin == null) throw new BusinessException(ErrorCode.SERVICE_UNAVAILABLE, "Magpie 网关未配置");
        return origin.resolve("/_hundun/sso").toString();
    }

    public Launch issue(CurrentUser.Context user, String bearer) {
        requireEntitlement(user);
        String code = AdminAppGatewayService.randomToken();
        String binding = user.id() + ":" + AdminAppGatewayService.sha256(bearer);
        redis.opsForValue().set(RedisKeys.magpieLaunch(hashHandle(code)), binding, LAUNCH_LIFETIME);
        return new Launch(redeemUrl(), code);
    }

    public String redeem(String code) {
        String key = RedisKeys.magpieLaunch(hashHandle(code));
        String binding = redis.opsForValue().getAndDelete(key);
        verifyBinding(binding);
        String cookie = AdminAppGatewayService.randomToken();
        redis.opsForValue().set(RedisKeys.magpieSession(hashHandle(cookie)), binding, SESSION_LIFETIME);
        return cookie;
    }

    public void authorize(String cookie) {
        String binding = redis.opsForValue().get(RedisKeys.magpieSession(hashHandle(cookie)));
        verifyBinding(binding);
    }

    private CurrentUser.Context verifyBinding(String binding) {
        if (binding == null || !binding.matches("[1-9][0-9]{0,18}:[a-f0-9]{64}")) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }
        long userId = Long.parseLong(binding.substring(0, binding.indexOf(':')));
        String bearer = redis.opsForValue().get(RedisKeys.token(userId));
        if (bearer == null || !AdminAppGatewayService.constantTimeEquals(
                binding.substring(binding.indexOf(':') + 1), AdminAppGatewayService.sha256(bearer))) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }
        CurrentUser.Context user = AuthFilter.authenticate(bearer, sessions, users, identities);
        if (user.id() != userId) throw new BusinessException(ErrorCode.UNAUTHORIZED);
        requireEntitlement(user);
        return user;
    }

    private void requireEntitlement(CurrentUser.Context user) {
        if (origin == null) throw new BusinessException(ErrorCode.FORBIDDEN);
        var entry = entries.entry(SERVICE_CODE, user);
        if (entry.entryType() != ServiceEntryType.EXTERNAL || !isTarget(entry.code(), entry.url())) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
    }

    private static String hashHandle(String value) {
        if (value == null || !HANDLE.matcher(value).matches()) throw new BusinessException(ErrorCode.UNAUTHORIZED);
        return AdminAppGatewayService.sha256(value);
    }

    public record Launch(String action, String code) {
    }
}
