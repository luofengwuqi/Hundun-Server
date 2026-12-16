package com.hundun.server.common;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Component;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.Arrays;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 请求相关的取值工具。
 */
@Component
public final class RequestUtil {

    private final Set<String> trustedProxyIps;

    public RequestUtil(AppProperties properties) {
        String configured = properties.getTrustedProxyIps();
        this.trustedProxyIps = configured == null || configured.isBlank()
                ? Set.of()
                : Arrays.stream(configured.split(","))
                        .map(String::trim)
                        .filter(value -> !value.isEmpty())
                        .map(value -> {
                            String address = normalizeAddress(value);
                            if (address.isEmpty()) {
                                throw new IllegalArgumentException("TRUSTED_PROXY_IPS 必须使用 IP 地址");
                            }
                            return address;
                        })
                        .collect(Collectors.toUnmodifiableSet());
    }

    /**
     * 默认使用 socket 对端地址。只有 socket 对端明确配置为可信反代时才读取转发头；
     * 反代必须覆盖而不是追加客户端提供的 X-Forwarded-For。
     */
    public String clientIp(HttpServletRequest request) {
        String remoteAddress = request.getRemoteAddr();
        if (!trustedProxyIps.contains(normalizeAddress(remoteAddress))) {
            return remoteAddress;
        }

        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded == null || forwarded.isBlank() || forwarded.length() > 4096) {
            return remoteAddress;
        }
        String[] addresses = forwarded.split(",", -1);
        if (addresses.length > 32) return remoteAddress;
        for (int index = addresses.length - 1; index >= 0; index--) {
            String address = normalizeAddress(addresses[index].trim());
            if (address.isEmpty()) return remoteAddress;
            if (!trustedProxyIps.contains(address)) return address;
        }
        return remoteAddress;
    }

    private static String normalizeAddress(String value) {
        if (value == null || value.isBlank()) return "";
        boolean ipv4 = value.matches("[0-9]{1,3}(\\.[0-9]{1,3}){3}");
        boolean ipv6 = value.contains(":") && value.matches("[0-9a-fA-F:.]+");
        if (!ipv4 && !ipv6) return "";
        if (ipv4) {
            for (String segment : value.split("\\.")) {
                if (segment.isEmpty() || segment.length() > 3 || Integer.parseInt(segment) > 255
                        || segment.length() > 1 && segment.charAt(0) == '0') return "";
            }
            return value;
        }
        if (value.chars().anyMatch(character -> character > 127)) {
            return "";
        }
        try {
            return InetAddress.getByName(value).getHostAddress().toLowerCase(Locale.ROOT);
        } catch (UnknownHostException ex) {
            return "";
        }
    }
}
