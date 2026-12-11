package com.hundun.server.common;

import com.hundun.server.auth.MailService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 能力探测（公开）：前端拿它决定要不要渲染"邮箱验证码登录"。
 * 比构建期变量准——同一个前端包，换个后端配置就知道自己能不能用。
 */
@RestController
@RequestMapping("/api")
public class CapabilitiesController {

    private final MailService mailService;

    public CapabilitiesController(MailService mailService) {
        this.mailService = mailService;
    }

    @GetMapping("/capabilities")
    public ApiResponse<Capabilities> capabilities() {
        return ApiResponse.ok(new Capabilities(mailService.isEnabled()));
    }

    public record Capabilities(boolean smtp) {
    }
}
