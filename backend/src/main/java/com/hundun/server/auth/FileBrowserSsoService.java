package com.hundun.server.auth;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hundun.server.common.BusinessException;
import com.hundun.server.common.CurrentUser;
import com.hundun.server.common.ErrorCode;
import com.hundun.server.common.RedisKeys;
import com.hundun.server.service.ServiceEntryService;
import com.hundun.server.user.IdentityMapper;
import com.hundun.server.user.UserMapper;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Base64;
import java.util.regex.Pattern;

@Service
public class FileBrowserSsoService {

    static final String COOKIE_NAME = "__Host-HUNDUN_FILES";
    static final String LAN_COOKIE_NAME = "HUNDUN_FILES_LAN";
    static final Duration SESSION_LIFETIME = Duration.ofMinutes(30);

    private static final Duration LAUNCH_LIFETIME = Duration.ofSeconds(45);
    private static final Pattern HANDLE = Pattern.compile("[A-Za-z0-9_-]{43}");
    private static final Pattern JWT = Pattern.compile("[A-Za-z0-9_-]+\\.[A-Za-z0-9_-]+\\.[A-Za-z0-9_-]+");

    private final StringRedisTemplate redis;
    private final SessionService sessions;
    private final UserMapper users;
    private final IdentityMapper identities;
    private final ServiceEntryService entries;
    private final FileBrowserSsoTarget target;
    private final ObjectMapper json;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();

    public FileBrowserSsoService(StringRedisTemplate redis, SessionService sessions, UserMapper users,
                                 IdentityMapper identities, ServiceEntryService entries,
                                 FileBrowserSsoTarget target, ObjectMapper json) {
        this.redis = redis;
        this.sessions = sessions;
        this.users = users;
        this.identities = identities;
        this.entries = entries;
        this.target = target;
        this.json = json;
    }

    public Launch issue(CurrentUser.Context user, String bearer) {
        return issue(user, bearer, null);
    }

    public Launch issue(CurrentUser.Context user, String bearer, String lanMainOrigin) {
        requireEntitlement(user);
        String code = AdminAppGatewayService.randomToken();
        String binding = user.id() + ":" + AdminAppGatewayService.sha256(bearer);
        java.net.URI lanRedeem = target.lanRedeemUrl(lanMainOrigin);
        String action = lanRedeem != null ? lanRedeem.toString() : null;
        String scope = action != null ? "lan" : "pub";
        if (action == null) {
            action = target.redeemUrl().toString();
        }
        redis.opsForValue().set(RedisKeys.fileBrowserLaunch(hashHandle(code)), scope + ":" + binding, LAUNCH_LIFETIME);
        return new Launch(action, code);
    }

    public String redeem(String code) {
        return redeem(code, false);
    }

    public String redeem(String code, boolean lanGateway) {
        String launchKey = RedisKeys.fileBrowserLaunch(hashHandle(code));
        String stored = redis.opsForValue().getAndDelete(launchKey);
        String expectedScope = lanGateway ? "lan" : "pub";
        String binding = stored != null && stored.startsWith(expectedScope + ":")
                ? stored.substring(expectedScope.length() + 1) : null;
        CurrentUser.Context user = verifyBinding(binding);
        String token = login(upstreamUsername(user.id()));
        verifyBinding(binding);

        String cookie = AdminAppGatewayService.randomToken();
        redis.opsForValue().set(RedisKeys.fileBrowserSession(hashHandle(cookie)),
                binding + ":" + token, SESSION_LIFETIME);
        return cookie;
    }

    public Credentials authorize(String cookie) {
        String binding = redis.opsForValue().get(RedisKeys.fileBrowserSession(hashHandle(cookie)));
        if (binding == null) throw new BusinessException(ErrorCode.UNAUTHORIZED);
        int separator = binding.lastIndexOf(':');
        if (separator < 0) throw new BusinessException(ErrorCode.UNAUTHORIZED);
        CurrentUser.Context user = verifyBinding(binding.substring(0, separator));
        return new Credentials(upstreamUsername(user.id()), binding.substring(separator + 1));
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
        if (target.browserOrigin() == null || !entries.entry(FileBrowserSsoTarget.SERVICE_CODE, user).fileBrowserSso()) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
    }

    private String login(String username) {
        var request = HttpRequest.newBuilder(target.upstreamLogin())
                .header("X-Hundun-File-User", username)
                .timeout(Duration.ofSeconds(7))
                .POST(HttpRequest.BodyPublishers.noBody())
                .build();
        try {
            var response = http.send(request, HttpResponse.BodyHandlers.ofString());
            String token = response.body();
            if (response.statusCode() == 200 && token.length() <= 2048 && JWT.matcher(token).matches()) {
                String payload = token.split("\\.")[1];
                var account = json.readTree(Base64.getUrlDecoder().decode(payload)).path("user");
                if (username.equals(account.path("username").asText())
                        && account.path("perm").path("admin").isBoolean()
                        && !account.path("perm").path("admin").asBoolean()
                        && account.path("perm").path("execute").isBoolean()
                        && !account.path("perm").path("execute").asBoolean()) {
                    return token;
                }
            }
        } catch (IOException | IllegalArgumentException ex) {
            throw new BusinessException(ErrorCode.SERVICE_UNAVAILABLE, "文件站暂时无法登录");
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }
        throw new BusinessException(ErrorCode.SERVICE_UNAVAILABLE, "文件站暂时无法登录");
    }

    private static String hashHandle(String value) {
        if (value == null || !HANDLE.matcher(value).matches()) throw new BusinessException(ErrorCode.UNAUTHORIZED);
        return AdminAppGatewayService.sha256(value);
    }

    private static String upstreamUsername(long userId) {
        return "hundun-" + userId;
    }

    public record Launch(String action, String code) {
    }

    public record Credentials(String username, String token) {
    }
}
