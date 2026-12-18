package com.hundun.server.common;

/**
 * Redis key 约定，集中在一处，避免各处拼字符串。
 */
public final class RedisKeys {

    private RedisKeys() {
    }

    /** 会话：token:{userId} → 完整 JWT，TTL 30 分钟滑动续期。 */
    public static String token(long userId) {
        return "token:" + userId;
    }

    /** 管理应用子路径会话：gateway:admin-app:{sha256(cookie)} → userId:sha256(activeToken)。 */
    public static String adminAppGateway(String cookieHash) {
        return "gateway:admin-app:" + cookieHash;
    }

    /** 邮箱验证码：email:code:{email} → 6 位码，TTL 5 分钟。 */
    public static String emailCode(String email) {
        return "email:code:" + email.toLowerCase();
    }

    /** 限流计数：rl:{scene}:{dimension}:{value}。 */
    public static String rateLimit(String scene, String dimension, String value) {
        return "rl:" + scene + ":" + dimension + ":" + value;
    }
}
