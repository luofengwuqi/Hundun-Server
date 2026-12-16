package com.hundun.server.common;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 基于 Redis 的固定窗口计数限流。
 * 计数键由调用方给全（含场景、维度与取值），窗口内超过上限即拒绝。
 */
@Component
public class RateLimiter {

    private static final DefaultRedisScript<Long> ACQUIRE_SCRIPT = new DefaultRedisScript<>(
            "local count = redis.call('INCR', KEYS[1]); "
                    + "if count == 1 or redis.call('TTL', KEYS[1]) < 0 then "
                    + "redis.call('EXPIRE', KEYS[1], ARGV[1]); end; "
                    + "return count;",
            Long.class);

    private final StringRedisTemplate redis;

    public RateLimiter(StringRedisTemplate redis) {
        this.redis = redis;
    }

    /**
     * 尝试占用一次配额。
     *
     * @return true = 未超限；false = 已达上限，调用方应返回 429
     */
    public boolean tryAcquire(String key, int max, int windowSeconds) {
        Long count = redis.execute(ACQUIRE_SCRIPT, List.of(key), String.valueOf(windowSeconds));
        if (count == null) {
            return false;
        }
        return count <= max;
    }
}
