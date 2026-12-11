package com.hundun.server.common;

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

    private final AppProperties properties;

    public CapabilitiesController(AppProperties properties) {
        this.properties = properties;
    }

    @GetMapping("/capabilities")
    public ApiResponse<Capabilities> capabilities() {
        AppProperties.Mail mail = properties.getMail();
        boolean smtp = mail.isEnabled() && mail.getSmtpHost() != null && !mail.getSmtpHost().isBlank();
        return ApiResponse.ok(new Capabilities(smtp));
    }

    public record Capabilities(boolean smtp) {
    }
}
