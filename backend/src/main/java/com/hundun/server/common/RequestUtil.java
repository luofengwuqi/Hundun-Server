package com.hundun.server.common;

import jakarta.servlet.http.HttpServletRequest;

/**
 * 请求相关的取值工具。
 */
public final class RequestUtil {

    private RequestUtil() {
    }

    /**
     * 取客户端 IP。生产环境在 Nginx 反代之后，以 X-Forwarded-For 第一段为准；
     * 没有该头（直连开发）时退回 socket 对端地址。
     */
    public static String clientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
