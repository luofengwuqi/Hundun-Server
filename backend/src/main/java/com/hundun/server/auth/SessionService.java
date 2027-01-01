package com.hundun.server.auth;

import com.hundun.server.common.AppProperties;
import com.hundun.server.common.BusinessException;
import com.hundun.server.common.ErrorCode;
import com.hundun.server.common.RedisKeys;
import com.hundun.server.user.User;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.List;

/**
 * 同账号的登录会话分别续期和退出；管理操作可一次吊销该账号的所有会话（IMPLEMENTATION §5）。
 */
@Service
public class SessionService {

    private static final DefaultRedisScript<Long> ISSUE_SCRIPT = new DefaultRedisScript<>("""
            local now = tonumber(redis.call('TIME')[1])
            local ttl = tonumber(ARGV[3])
            local entries = redis.call('HGETALL', KEYS[1])
            for index = 1, #entries, 2 do
                local deadline = tonumber(string.match(entries[index + 1], '^(%d+):'))
                if not deadline or deadline <= now then
                    redis.call('HDEL', KEYS[1], entries[index])
                end
            end
            redis.call('HSET', KEYS[1], ARGV[1], (now + ttl) .. ':' .. ARGV[2])
            if redis.call('TTL', KEYS[1]) < ttl then redis.call('EXPIRE', KEYS[1], ttl) end
            return 1
            """, Long.class);

    private static final DefaultRedisScript<Long> VERIFY_AND_REFRESH_SCRIPT = new DefaultRedisScript<>("""
            local entry = redis.call('HGET', KEYS[1], ARGV[1])
            if not entry then
                if redis.call('GET', KEYS[2]) ~= ARGV[2] then return 0 end
                redis.call('EXPIRE', KEYS[2], ARGV[3])
                return 1
            end
            local deadline, token = string.match(entry, '^(%d+):(.+)$')
            local now = tonumber(redis.call('TIME')[1])
            if not deadline or tonumber(deadline) <= now then
                redis.call('HDEL', KEYS[1], ARGV[1])
                return 0
            end
            if token ~= ARGV[2] then return 0 end
            local ttl = tonumber(ARGV[3])
            redis.call('HSET', KEYS[1], ARGV[1], (now + ttl) .. ':' .. token)
            if redis.call('TTL', KEYS[1]) < ttl then redis.call('EXPIRE', KEYS[1], ttl) end
            return 1
            """, Long.class);

    private static final DefaultRedisScript<Long> REVOKE_MATCHING_SCRIPT = new DefaultRedisScript<>("""
            redis.call('HDEL', KEYS[1], ARGV[1])
            if redis.call('GET', KEYS[2]) == ARGV[2] then redis.call('DEL', KEYS[2]) end
            return 1
            """, Long.class);

    private final StringRedisTemplate redis;
    private final JwtUtil jwtUtil;
    private final Duration idleTimeout;

    public SessionService(StringRedisTemplate redis, JwtUtil jwtUtil, AppProperties properties) {
        this.redis = redis;
        this.jwtUtil = jwtUtil;
        this.idleTimeout = Duration.ofMinutes(properties.getSession().getIdleMinutes());
    }

    public String issue(User user) {
        String token = jwtUtil.issue(user.getId(), user.getUsername());
        redis.execute(ISSUE_SCRIPT, List.of(RedisKeys.sessions(user.getId())),
                AdminAppGatewayService.sha256(token), token, String.valueOf(idleTimeout.toSeconds()));
        return token;
    }

    /**
     * 校验票据并续期。
     *
     * @return 用户 id
     * @throws BusinessException 未登录或会话已失效（401）
     */
    public long verify(String token) {
        long userId = jwtUtil.verifyId(token);
        Long result = redis.execute(VERIFY_AND_REFRESH_SCRIPT, keys(userId),
                AdminAppGatewayService.sha256(token), token, String.valueOf(idleTimeout.toSeconds()));
        if (!Long.valueOf(1).equals(result)) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }
        return userId;
    }

    String boundToken(long userId, String tokenHash) {
        String entry = redis.<String, String>opsForHash().get(RedisKeys.sessions(userId), tokenHash);
        String token;
        if (entry == null) {
            token = redis.opsForValue().get(RedisKeys.legacyToken(userId));
        } else {
            int separator = entry.indexOf(':');
            token = separator > 0 && separator < entry.length() - 1 ? entry.substring(separator + 1) : null;
        }
        if (token == null || !AdminAppGatewayService.constantTimeEquals(
                tokenHash, AdminAppGatewayService.sha256(token))) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }
        return token;
    }

    public void revoke(long userId) {
        redis.delete(keys(userId));
    }

    public void revoke(long userId, String token) {
        if (token == null || token.isBlank()) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }
        redis.execute(REVOKE_MATCHING_SCRIPT, keys(userId), AdminAppGatewayService.sha256(token), token);
    }

    private static List<String> keys(long userId) {
        return List.of(RedisKeys.sessions(userId), RedisKeys.legacyToken(userId));
    }
}
