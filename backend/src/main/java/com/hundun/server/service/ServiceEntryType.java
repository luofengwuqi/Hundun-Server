package com.hundun.server.service;

import com.hundun.server.common.BusinessException;
import com.hundun.server.common.ErrorCode;
import com.hundun.server.common.UrlValidator;

import java.net.URI;
import java.util.Locale;

public enum ServiceEntryType {
    INTERNAL,
    EXTERNAL;

    public static ServiceEntryType infer(String url) {
        return url != null && url.startsWith("/") && !url.startsWith("//") ? INTERNAL : EXTERNAL;
    }

    public static boolean isAdminRoute(String url) {
        return "/admin".equals(url) || "/write".equals(url) || "/admin/host-monitor".equals(url);
    }

    public String requireUrl(String value, String category) {
        String url = UrlValidator.requireWebUrl(value);
        if (this == EXTERNAL) {
            if (url.startsWith("/")) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "独立应用需要完整的 http(s) URL");
            }
            return url;
        }
        if ("/".equals(url)) {
            return url;
        }
        if (!isAdminRoute(url)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "请选择已注册的站内服务路由");
        }
        if (!"A".equals(category)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "管理员路由仅适用于 A 类服务");
        }
        return url;
    }

    public boolean isPlaceholder(String validatedUrl) {
        if (this == INTERNAL) {
            return false;
        }
        String host = URI.create(validatedUrl).getHost().toLowerCase(Locale.ROOT);
        return "invalid".equals(host) || "invalid.".equals(host)
                || host.endsWith(".invalid") || host.endsWith(".invalid.");
    }
}
