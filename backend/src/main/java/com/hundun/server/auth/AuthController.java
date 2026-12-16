package com.hundun.server.auth;

import com.hundun.server.auth.dto.AuthResponse;
import com.hundun.server.auth.dto.EmailCodeLoginRequest;
import com.hundun.server.auth.dto.EmailLoginRequest;
import com.hundun.server.auth.dto.PhoneLoginRequest;
import com.hundun.server.auth.dto.RegisterRequest;
import com.hundun.server.auth.dto.SendEmailCodeRequest;
import com.hundun.server.auth.dto.UsernameLoginRequest;
import com.hundun.server.common.ApiResponse;
import com.hundun.server.common.CurrentUser;
import com.hundun.server.common.RequestUtil;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 注册、登录、验证码与登出（IMPLEMENTATION §4）。
 * 统一响应 { code, message, data }；错误用标准 HTTP 状态。
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final EmailCodeService emailCodeService;
    private final RequestUtil requestUtil;

    public AuthController(AuthService authService, EmailCodeService emailCodeService, RequestUtil requestUtil) {
        this.authService = authService;
        this.emailCodeService = emailCodeService;
        this.requestUtil = requestUtil;
    }

    @PostMapping("/register")
    public ApiResponse<AuthResponse> register(@Valid @RequestBody RegisterRequest request,
                                               HttpServletRequest httpRequest) {
        return ApiResponse.ok(authService.register(request, requestUtil.clientIp(httpRequest)));
    }

    @PostMapping("/login/username")
    public ApiResponse<AuthResponse> loginByUsername(@Valid @RequestBody UsernameLoginRequest request,
                                                     HttpServletRequest httpRequest) {
        return ApiResponse.ok(authService.loginByUsername(request, requestUtil.clientIp(httpRequest)));
    }

    @PostMapping("/login/phone")
    public ApiResponse<AuthResponse> loginByPhone(@Valid @RequestBody PhoneLoginRequest request,
                                                  HttpServletRequest httpRequest) {
        return ApiResponse.ok(authService.loginByPhone(request, requestUtil.clientIp(httpRequest)));
    }

    @PostMapping("/login/email")
    public ApiResponse<AuthResponse> loginByEmail(@Valid @RequestBody EmailLoginRequest request,
                                                  HttpServletRequest httpRequest) {
        return ApiResponse.ok(authService.loginByEmail(request, requestUtil.clientIp(httpRequest)));
    }

    @PostMapping("/login/email-code")
    public ApiResponse<AuthResponse> loginByEmailCode(@Valid @RequestBody EmailCodeLoginRequest request,
                                                      HttpServletRequest httpRequest) {
        return ApiResponse.ok(authService.loginByEmailCode(request, requestUtil.clientIp(httpRequest)));
    }

    @PostMapping("/email-code/send")
    public ApiResponse<Void> sendEmailCode(@Valid @RequestBody SendEmailCodeRequest request,
                                           HttpServletRequest httpRequest) {
        emailCodeService.sendCode(request.email(), requestUtil.clientIp(httpRequest));
        return ApiResponse.ok();
    }

    @PostMapping("/logout")
    public ApiResponse<Void> logout(HttpServletRequest request) {
        authService.logout(CurrentUser.require().id(), AuthFilter.extractBearer(request));
        return ApiResponse.ok();
    }
}
