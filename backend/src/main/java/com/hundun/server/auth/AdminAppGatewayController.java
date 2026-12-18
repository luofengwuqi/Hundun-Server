package com.hundun.server.auth;

import com.hundun.server.common.ApiResponse;
import com.hundun.server.common.CurrentUser;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RestController;

/**
 * 管理应用子路径网关：
 * POST /api/admin/apps/session 使用现有 Bearer 会话换取 HttpOnly 管理入口 Cookie；
 * GET  /api/admin/apps/authorize 供 Nginx auth_request 逐请求校验（不经过 Bearer 登录过滤器）。
 */
@RestController
@RequestMapping("/api/admin/apps")
public class AdminAppGatewayController {

    private final AdminAppGatewayService gatewayService;

    public AdminAppGatewayController(AdminAppGatewayService gatewayService) {
        this.gatewayService = gatewayService;
    }

    @PostMapping("/session")
    public ApiResponse<Void> createSession(HttpServletRequest request, HttpServletResponse response) {
        CurrentUser.Context user = CurrentUser.requireAdmin();
        String cookieValue = gatewayService.issue(user.id(), AuthFilter.extractBearer(request));
        ResponseCookie cookie = ResponseCookie.from(AdminAppGatewayService.COOKIE_NAME, cookieValue)
                .httpOnly(true)
                .secure(gatewayService.cookieSecure())
                .sameSite("Lax")
                .path(AdminAppGatewayService.COOKIE_PATH)
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
        return ApiResponse.ok();
    }

    @RequestMapping(value = "/authorize", method = {RequestMethod.GET, RequestMethod.HEAD})
    public ResponseEntity<Void> authorize(HttpServletRequest request) {
        gatewayService.requireAdminAccess(
                AdminAppGatewayService.readCookie(request),
                AuthFilter.extractBearer(request));
        return ResponseEntity.noContent()
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .build();
    }
}
