package com.hundun.server.common;

/**
 * Redis key 约定，集中在一处，避免各处拼字符串。
 */
public final class RedisKeys {

    private RedisKeys() {
    }

    public static String sessions(long userId) {
        return "sessions:" + userId;
    }

    public static String legacyToken(long userId) {
        return "token:" + userId;
    }

    /** 管理应用子路径会话：gateway:admin-app:{sha256(cookie)} → userId:sha256(activeToken)。 */
    public static String adminAppGateway(String cookieHash) {
        return "gateway:admin-app:" + cookieHash;
    }

    public static String fileBrowserLaunch(String codeHash) {
        return "gateway:file-browser:launch:" + codeHash;
    }

    public static String fileBrowserSession(String cookieHash) {
        return "gateway:file-browser:session:" + cookieHash;
    }

    public static String magpieLaunch(String codeHash) {
        return "gateway:magpie:launch:" + codeHash;
    }

    public static String magpieSession(String cookieHash) {
        return "gateway:magpie:session:" + cookieHash;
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
