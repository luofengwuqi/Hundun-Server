package com.hundun.server.common;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * 基于 Redis 的固定窗口计数限流。
 * 计数键由调用方给全（含场景、维度与取值），窗口内超过上限即拒绝。
 */
@Component
public class RateLimiter {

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
        Long count = redis.opsForValue().increment(key);
        if (count == null) {
            return false;
        }
        if (count == 1L || redis.getExpire(key) < 0) {
            // 首次计数或计数键丢失过期时间时补上窗口，避免成为永久键
            redis.expire(key, Duration.ofSeconds(windowSeconds));
        }
        return count <= max;
    }
}
