package com.hundun.server.auth;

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
 * 会话：登录签发 JWT 并写 Redis token:{id}，TTL 30 分钟滑动窗口（IMPLEMENTATION §5）。
 * 登出 / 禁用 / 删号即删 key，会话立即失效。
 */
@Service
public class SessionService {

    static final Duration SESSION_TTL = Duration.ofMinutes(30);

    private static final DefaultRedisScript<Long> VERIFY_AND_REFRESH_SCRIPT = new DefaultRedisScript<>(
            "if redis.call('GET', KEYS[1]) ~= ARGV[1] then return 0 end; "
                    + "redis.call('EXPIRE', KEYS[1], ARGV[2]); return 1;",
            Long.class);
    private static final DefaultRedisScript<Long> REVOKE_MATCHING_SCRIPT = new DefaultRedisScript<>(
            "if redis.call('GET', KEYS[1]) ~= ARGV[1] then return 0 end; "
                    + "return redis.call('DEL', KEYS[1]);",
            Long.class);

    private final StringRedisTemplate redis;
    private final JwtUtil jwtUtil;

    public SessionService(StringRedisTemplate redis, JwtUtil jwtUtil) {
        this.redis = redis;
        this.jwtUtil = jwtUtil;
    }

    /** 签发新会话；同一用户只保留最新一张票，旧票随之作废。 */
    public String issue(User user) {
        String token = jwtUtil.issue(user.getId(), user.getUsername());
        redis.opsForValue().set(RedisKeys.token(user.getId()), token, SESSION_TTL);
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
        Long result = redis.execute(VERIFY_AND_REFRESH_SCRIPT, List.of(RedisKeys.token(userId)),
                token, String.valueOf(SESSION_TTL.toSeconds()));
        if (!Long.valueOf(1).equals(result)) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }
        return userId;
    }

    /** 立即吊销某用户的会话。 */
    public void revoke(long userId) {
        redis.delete(RedisKeys.token(userId));
    }

    public void revoke(long userId, String token) {
        if (token == null || token.isBlank()) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }
        redis.execute(REVOKE_MATCHING_SCRIPT, List.of(RedisKeys.token(userId)), token);
    }
}
