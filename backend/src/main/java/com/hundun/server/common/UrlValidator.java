package com.hundun.server.common;

import java.net.URI;
import java.net.URISyntaxException;

public final class UrlValidator {

    private UrlValidator() {
    }

    public static String requireWebUrl(String value) {
        String url = value == null ? "" : value.trim();
        if (url.isEmpty() || url.contains("\\") || url.chars().anyMatch(Character::isISOControl)) {
            throw invalidUrl();
        }
        try {
            URI parsed = new URI(url);
            if (url.startsWith("/") && !url.startsWith("//") && parsed.getRawAuthority() == null) {
                return url;
            }
            String scheme = parsed.getScheme();
            int port = parsed.getPort();
            if (("https".equalsIgnoreCase(scheme) || "http".equalsIgnoreCase(scheme))
                    && parsed.getHost() != null && parsed.getRawUserInfo() == null
                    && (port == -1 || port > 0 && port <= 65535)) {
                return url;
            }
        } catch (URISyntaxException ex) {
            throw invalidUrl();
        }
        throw invalidUrl();
    }

    private static BusinessException invalidUrl() {
        return new BusinessException(ErrorCode.BAD_REQUEST, "地址必须是有效的站内路径或 http(s) 地址");
    }
}
