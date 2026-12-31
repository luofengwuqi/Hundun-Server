package com.hundun.server.common;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * 判断当前主站请求是否来自内网入口，并返回匹配的内网来源（如 http://192.168.0.119:5578）。
 * 仅认 APP_ADDITIONAL_ORIGINS 中配置的来源，避免客户端伪造 Origin 跳转到非预期内网地址。
 */
@Component
public class LanOriginResolver {

    private final List<String> lanOrigins;

    public LanOriginResolver(AppProperties properties) {
        String raw = properties.getAdditionalOrigins();
        this.lanOrigins = raw == null || raw.isBlank()
                ? List.of()
                : Arrays.stream(raw.split(","))
                        .map(String::trim)
                        .filter(s -> !s.isEmpty())
                        .map(LanOriginResolver::normalizeHttpOrigin)
                        .toList();
    }

    public String resolve(HttpServletRequest request) {
        String origin = request.getHeader("Origin");
        if (origin != null && !origin.isBlank()) {
            String normalized = tryNormalize(origin);
            if (normalized != null && lanOrigins.contains(normalized)) {
                return normalized;
            }
        }
        String host = request.getHeader("Host");
        if (host != null) {
            for (String lanOrigin : lanOrigins) {
                URI uri = URI.create(lanOrigin);
                if (host.equalsIgnoreCase(uri.getHost()) || host.equalsIgnoreCase(uri.getAuthority())) {
                    return lanOrigin;
                }
            }
        }
        return null;
    }

    private static String tryNormalize(String value) {
        try {
            return normalizeHttpOrigin(value);
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    private static String normalizeHttpOrigin(String value) {
        try {
            URI uri = new URI(value.trim());
            if (!"http".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null || uri.getUserInfo() != null
                    || uri.getRawQuery() != null || uri.getRawFragment() != null
                    || !(uri.getRawPath().isEmpty() || "/".equals(uri.getRawPath()))) {
                throw new IllegalArgumentException("LAN origin must be http origin");
            }
            return "http://" + uri.getHost().toLowerCase(Locale.ROOT)
                    + (uri.getPort() == -1 ? "" : ":" + uri.getPort());
        } catch (URISyntaxException ex) {
            throw new IllegalArgumentException("Invalid LAN origin", ex);
        }
    }
}
