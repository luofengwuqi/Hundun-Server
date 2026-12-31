package com.hundun.server.auth;

import com.hundun.server.common.ApiResponse;
import com.hundun.server.common.AppProperties;
import com.hundun.server.common.BusinessException;
import com.hundun.server.common.CurrentUser;
import com.hundun.server.common.ErrorCode;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;

@RestController
public class MagpieSsoController {

    static final String REDEEM = "/api/magpie-sso/redeem";
    static final String AUTHORIZE = "/api/magpie-sso/authorize";

    private final MagpieSsoService sso;
    private final String mainOrigin;

    public MagpieSsoController(MagpieSsoService sso, AppProperties properties) {
        this.sso = sso;
        this.mainOrigin = originOf(properties.getOrigin());
    }

    @PostMapping("/api/services/{code}/magpie-launch")
    public ApiResponse<MagpieSsoService.Launch> launch(@PathVariable String code, HttpServletRequest request) {
        if (!MagpieSsoService.SERVICE_CODE.equals(code)) {
            throw new BusinessException(ErrorCode.NOT_FOUND);
        }
        return ApiResponse.ok(sso.issue(CurrentUser.require(), AuthFilter.extractBearer(request)));
    }

    @PostMapping(value = REDEEM, consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE)
    public ResponseEntity<Void> redeem(@RequestParam String code, HttpServletRequest request) {
        requireFileHost(request);
        String origin = request.getHeader(HttpHeaders.ORIGIN);
        if (request.getQueryString() != null || origin == null || !origin.equals(mainOrigin)) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
        String handle = sso.redeem(code);
        ResponseCookie cookie = ResponseCookie.from(MagpieSsoService.COOKIE_NAME, handle)
                .secure(true).httpOnly(true).sameSite("Lax").path("/")
                .maxAge(MagpieSsoService.SESSION_LIFETIME).build();
        return ResponseEntity.ok()
                .contentType(MediaType.TEXT_HTML)
                .header("Refresh", "0; url=/")
                .header(HttpHeaders.SET_COOKIE, cookie.toString())
                .build();
    }

    @GetMapping(AUTHORIZE)
    public ResponseEntity<Void> authorize(
            @CookieValue(name = MagpieSsoService.COOKIE_NAME, required = false) String cookie,
            HttpServletRequest request) {
        requireFileHost(request);
        try {
            sso.authorize(cookie);
            return ResponseEntity.noContent().build();
        } catch (BusinessException ex) {
            return ResponseEntity.status(ex.getErrorCode() == ErrorCode.UNAUTHORIZED
                    ? HttpStatus.UNAUTHORIZED : HttpStatus.FORBIDDEN).build();
        }
    }

    private void requireFileHost(HttpServletRequest request) {
        String browserOrigin = sso.browserOrigin();
        if (browserOrigin == null || !URI.create(browserOrigin).getHost()
                .equalsIgnoreCase(request.getServerName())) {
            throw new BusinessException(ErrorCode.NOT_FOUND);
        }
    }

    private static String originOf(String value) {
        URI uri = URI.create(value);
        return uri.getScheme() + "://" + uri.getRawAuthority();
    }
}
