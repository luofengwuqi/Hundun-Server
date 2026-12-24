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

    public FileBrowserSsoTarget(AppProperties properties) {
        var config = properties.getFileBrowserSso();
        if (config.getOrigin().isBlank() && config.getUpstream().isBlank()) {
            origin = null;
            upstream = null;
            return;
        }
        origin = requireOrigin(config.getOrigin(), true);
        upstream = requireOrigin(config.getUpstream(), false);
        URI mainOrigin = requireOrigin(properties.getOrigin(), true);
        if (origin.getHost().equalsIgnoreCase(mainOrigin.getHost())
                || origin.getHost().equalsIgnoreCase(upstream.getHost())) {
            throw new IllegalArgumentException("FileBrowser SSO requires a separate browser hostname and private upstream");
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
