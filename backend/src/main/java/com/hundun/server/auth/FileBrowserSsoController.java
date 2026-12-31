package com.hundun.server.auth;

import com.hundun.server.common.ApiResponse;
import com.hundun.server.common.AppProperties;
import com.hundun.server.common.BusinessException;
import com.hundun.server.common.CurrentUser;
import com.hundun.server.common.ErrorCode;
import com.hundun.server.common.LanOriginResolver;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

@RestController
public class FileBrowserSsoController {

    static final String REDEEM = "/api/file-browser-sso/redeem";
    static final String AUTHORIZE = "/api/file-browser-sso/authorize";

    private final FileBrowserSsoService sso;
    private final FileBrowserSsoTarget target;
    private final LanOriginResolver lanOriginResolver;
    private final String mainOrigin;
    private final Set<String> allowedMainOrigins;
    private final Set<String> allowedLanRedeemOrigins;

    public FileBrowserSsoController(FileBrowserSsoService sso, FileBrowserSsoTarget target,
                                    LanOriginResolver lanOriginResolver, AppProperties properties) {
        this.sso = sso;
        this.target = target;
        this.lanOriginResolver = lanOriginResolver;
        this.mainOrigin = normalizeOrigin(properties.getOrigin());
        this.allowedMainOrigins = allowedOrigins(mainOrigin, properties.getAdditionalOrigins());
        Set<String> redeemOrigins = new HashSet<>(allowedMainOrigins);
        String lanOrigins = properties.getFileBrowserSso().getLanOrigins();
        if (lanOrigins != null && !lanOrigins.isBlank()) {
            for (String value : lanOrigins.split(",")) {
                if (!value.isBlank()) {
                    redeemOrigins.add(normalizeOrigin(value));
                }
            }
        }
        this.allowedLanRedeemOrigins = Set.copyOf(redeemOrigins);
    }

    @PostMapping("/api/services/F2/launch")
    public ApiResponse<FileBrowserSsoService.Launch> launch(HttpServletRequest request) {
        String lanOrigin = lanOriginResolver.resolve(request);
        return ApiResponse.ok(sso.issue(CurrentUser.require(), AuthFilter.extractBearer(request), lanOrigin));
    }

    @PostMapping(value = REDEEM, consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE)
    public ResponseEntity<Void> redeem(@RequestParam String code, HttpServletRequest request) {
        requireFileHost(request);
        boolean lanGateway = isLanGateway(request);
        String origin = request.getHeader(HttpHeaders.ORIGIN);
        Set<String> allowedOrigins = lanGateway ? allowedLanRedeemOrigins : allowedMainOrigins;
        if (request.getQueryString() != null || origin == null || !allowedOrigins.contains(origin)) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
        String handle = sso.redeem(code, lanGateway);
        ResponseCookie cookie = ResponseCookie.from(
                        lanGateway ? FileBrowserSsoService.LAN_COOKIE_NAME : FileBrowserSsoService.COOKIE_NAME, handle)
                .secure(!lanGateway).httpOnly(true).sameSite(lanGateway ? "Lax" : "Strict").path("/")
                .maxAge(FileBrowserSsoService.SESSION_LIFETIME).build();
        if (lanGateway || !mainOrigin.equals(origin)) {
            return ResponseEntity.ok()
                    .contentType(MediaType.TEXT_HTML)
                    .header("Refresh", "0; url=/")
                    .header(HttpHeaders.SET_COOKIE, cookie.toString())
                    .build();
        }
        return ResponseEntity.status(HttpStatus.SEE_OTHER)
                .location(URI.create("/"))
                .header(HttpHeaders.SET_COOKIE, cookie.toString())
                .build();
    }

    @GetMapping(AUTHORIZE)
    public ResponseEntity<Void> authorize(
            @CookieValue(name = FileBrowserSsoService.COOKIE_NAME, required = false) String cookie,
            @CookieValue(name = FileBrowserSsoService.LAN_COOKIE_NAME, required = false) String lanCookie,
            HttpServletRequest request) {
        requireFileHost(request);
        try {
            var credentials = sso.authorize(isLanGateway(request) ? lanCookie : cookie);
            return ResponseEntity.noContent()
                    .header("X-Hundun-File-User", credentials.username())
                    .header("X-Hundun-File-Token", credentials.token())
                    .build();
        } catch (BusinessException ex) {
            return ResponseEntity.status(ex.getErrorCode() == ErrorCode.UNAUTHORIZED
                    ? HttpStatus.UNAUTHORIZED : HttpStatus.FORBIDDEN).build();
        }
    }

    private void requireFileHost(HttpServletRequest request) {
        boolean publicHost = target.browserOrigin() != null && URI.create(target.browserOrigin()).getHost()
                .equalsIgnoreCase(request.getServerName());
        if (!publicHost && !isLanGateway(request)) {
            throw new BusinessException(ErrorCode.NOT_FOUND);
        }
    }

    private boolean isLanGateway(HttpServletRequest request) {
        return "1".equals(request.getHeader("X-Hundun-Lan-Gateway"))
                && target.isLanBrowserHost(request.getServerName());
    }

    private static Set<String> allowedOrigins(String mainOrigin, String configured) {
        Set<String> origins = new HashSet<>();
        origins.add(mainOrigin);
        if (configured != null && !configured.isBlank()) {
            for (String value : configured.split(",")) {
                origins.add(normalizeOrigin(value));
            }
        }
        return Set.copyOf(origins);
    }

    private static String normalizeOrigin(String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Invalid main origin");
        }
        URI uri = URI.create(value.trim());
        String scheme = uri.getScheme();
        if (scheme == null || !("http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme))
                || uri.getHost() == null || uri.getUserInfo() != null
                || uri.getRawQuery() != null || uri.getRawFragment() != null
                || !(uri.getRawPath().isEmpty() || "/".equals(uri.getRawPath()))) {
            throw new IllegalArgumentException("Invalid main origin: " + value);
        }
        String normalizedScheme = scheme.toLowerCase(Locale.ROOT);
        String host = uri.getHost().toLowerCase(Locale.ROOT);
        int port = uri.getPort();
        if ((port == 80 && "http".equals(normalizedScheme))
                || (port == 443 && "https".equals(normalizedScheme))) {
            port = -1;
        }
        return normalizedScheme + "://" + host + (port == -1 ? "" : ":" + port);
    }
}
