package com.hundun.server.common;

import java.util.List;

/**
 * 当前请求的登录用户上下文。由鉴权 Filter 写入、请求结束清理，控制器只读。
 */
public final class CurrentUser {

    private static final ThreadLocal<Context> HOLDER = new ThreadLocal<>();

    private CurrentUser() {
    }

    public record Context(long id, String username, String email, String phone, List<String> identities) {

        public boolean hasIdentity(String type) {
            return identities.contains(type);
        }

        public boolean isAdmin() {
            return hasIdentity("ADMIN");
        }
    }

    public static void set(Context context) {
        HOLDER.set(context);
    }

    /** 未登录时抛 401，调用方不必再判空。 */
    public static Context require() {
        Context context = HOLDER.get();
        if (context == null) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }
        return context;
    }

    /** 管理接口入口：未登录 401，非管理员 403。 */
    public static Context requireAdmin() {
        Context context = require();
        if (!context.isAdmin()) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "需要管理员身份");
        }
        return context;
    }

    public static void clear() {
        HOLDER.remove();
    }
}
