package com.hundun.server.auth;

import com.hundun.server.common.AppProperties;
import org.springframework.stereotype.Component;

import java.net.URI;

@Component
public class FileBrowserSsoTarget {

    public static final String SERVICE_CODE = "F2";
    public static final String REDEEM_PATH = "/_hundun/sso";

    private final URI origin;
    private final URI upstream;
    private final java.util.List<URI> lanOrigins;

    public FileBrowserSsoTarget(AppProperties properties) {
        var config = properties.getFileBrowserSso();
        if (config.getOrigin().isBlank() && config.getUpstream().isBlank()) {
            origin = null;
            upstream = null;
            lanOrigins = java.util.List.of();
            return;
        }
        origin = requireOrigin(config.getOrigin(), true);
        upstream = requireOrigin(config.getUpstream(), false);
        URI mainOrigin = requireOrigin(properties.getOrigin(), true);
        if (origin.getHost().equalsIgnoreCase(mainOrigin.getHost())
                || origin.getHost().equalsIgnoreCase(upstream.getHost())) {
            throw new IllegalArgumentException("FileBrowser SSO requires a separate browser hostname and private upstream");
        }
        String configuredLan = config.getLanOrigins();
        if (configuredLan == null || configuredLan.isBlank()) {
            lanOrigins = java.util.List.of();
        } else {
            lanOrigins = java.util.Arrays.stream(configuredLan.split(","))
                    .map(String::trim)
                    .filter(s -> !s.isEmpty())
                    .map(value -> requireOrigin(value, false))
                    .toList();
        }
    }

    public boolean matches(String code, String url) {
        if (origin == null || !SERVICE_CODE.equals(code)) return false;
        URI destination = URI.create(url);
        return "https".equalsIgnoreCase(destination.getScheme())
                && origin.getHost().equalsIgnoreCase(destination.getHost())
                && httpsPort(origin) == httpsPort(destination);
    }

    public String browserOrigin() {
        return origin == null ? null : origin.toString();
    }

    public URI redeemUrl() {
        return origin.resolve(REDEEM_PATH);
    }

    public URI lanRedeemUrl(String lanOrigin) {
        URI lanFileOrigin = lanBrowserOrigin(lanOrigin);
        return lanFileOrigin == null ? null : lanFileOrigin.resolve(REDEEM_PATH);
    }

    public boolean matchesLan(String code, String url, String lanOrigin) {
        if (!SERVICE_CODE.equals(code) || lanOrigin == null || url == null || lanBrowserOrigin(lanOrigin) == null) {
            return false;
        }
        URI fileOrigin = lanBrowserOrigin(lanOrigin);
        URI destination = URI.create(url);
        String scheme = destination.getScheme();
        int port = destination.getPort() == -1
                ? ("https".equalsIgnoreCase(scheme) ? 443 : 80) : destination.getPort();
        int expectedPort = fileOrigin.getPort() == -1
                ? ("https".equalsIgnoreCase(fileOrigin.getScheme()) ? 443 : 80) : fileOrigin.getPort();
        return fileOrigin.getScheme().equalsIgnoreCase(scheme)
                && fileOrigin.getHost().equalsIgnoreCase(destination.getHost())
                && expectedPort == port;
    }

    public boolean isLanBrowserHost(String host) {
        if (host == null) return false;
        return lanOrigins.stream().anyMatch(u -> u.getHost().equalsIgnoreCase(host));
    }

    public boolean isAllowedLanOrigin(String origin) {
        return origin != null && lanOrigins.stream().anyMatch(u -> u.toString().equals(origin));
    }

    public URI lanBrowserOrigin(String lanOrigin) {
        if (lanOrigin == null || lanOrigin.isBlank() || lanOrigins.isEmpty()) return null;
        String host = URI.create(lanOrigin).getHost();
        return lanOrigins.stream()
                .filter(u -> u.getHost().equalsIgnoreCase(host))
                .findFirst()
                .orElse(lanOrigins.get(0));
    }

    public URI upstreamLogin() {
        return upstream.resolve("/api/login");
    }

    private static int httpsPort(URI uri) {
        return uri.getPort() == -1 ? 443 : uri.getPort();
    }

    private static URI requireOrigin(String value, boolean httpsOnly) {
        URI uri = URI.create(value);
        if (!("https".equals(uri.getScheme()) || !httpsOnly && "http".equals(uri.getScheme()))
                || uri.getHost() == null || uri.getUserInfo() != null || uri.getRawQuery() != null
                || uri.getRawFragment() != null || !(uri.getRawPath().isEmpty() || "/".equals(uri.getRawPath()))) {
            throw new IllegalArgumentException("Invalid FileBrowser SSO origin");
        }
        return URI.create(uri.getScheme() + "://" + uri.getRawAuthority()).normalize();
    }
}
