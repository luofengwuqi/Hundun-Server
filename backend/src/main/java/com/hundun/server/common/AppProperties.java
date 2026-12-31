package com.hundun.server.common;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;

/**
 * 应用级必填配置。绑定失败或校验不通过时启动失败，避免带着空配置运行。
 */
@Data
@Validated
@Component
@ConfigurationProperties(prefix = "app")
public class AppProperties {

    /** 对外域名，如 https://www.example.com */
    @NotBlank(message = "APP_ORIGIN 必填")
    private String origin;

    /** 额外可信浏览器来源（逗号分隔），用于内网入口等第二个访问来源。 */
    private String additionalOrigins = "";

    private String trustedProxyIps = "";

    @Valid
    private Jwt jwt = new Jwt();

    @Valid
    private Session session = new Session();

    @Valid
    private Mail mail = new Mail();

    @Valid
    private Upload upload = new Upload();

    @Valid
    private AndroidUpdate androidUpdate = new AndroidUpdate();

    private FileBrowserSso fileBrowserSso = new FileBrowserSso();

    private MagpieSso magpieSso = new MagpieSso();

    @Data
    public static class MagpieSso {
        private String origin = "";
    }

    @Data
    public static class FileBrowserSso {
        private String origin = "";
        private String upstream = "";
        /** 可选：内网 FileBrowser 网关 HTTPS/HTTP 来源（逗号分隔），仅用于内网入口跳转。 */
        private String lanOrigins = "";
    }

    @Data
    public static class Jwt {

        @NotBlank(message = "JWT_SECRET 必填")
        @Size(min = 32, message = "JWT_SECRET 至少 32 字节")
        private String secret;

        @Min(1)
        private int expirationHours;
    }

    @Data
    public static class Session {
        @Min(1)
        private int idleMinutes;

        @Min(1)
        private int adminAppIdleMinutes;
    }

    /** 邮件验证码为可选能力；SMTP 未配置时 M3 需优雅降级。 */
    @Data
    public static class Mail {
        private boolean enabled = false;
        private String smtpHost = "";
        private int smtpPort = 587;
        /** 调试 SMTP 可关掉鉴权与 STARTTLS（默认都开） */
        private boolean smtpAuth = true;
        private boolean smtpStarttls = true;
        /** 465 端口走 SSL；开了就不要开 starttls */
        private boolean smtpSsl = false;
        private String username = "";
        private String authCode = "";
    }

    /** 配图上传（D023）：只收 jpg/png/webp，落盘不用原文件名。 */
    @Data
    public static class Upload {
        private String dir = "./data/uploads";
        private String publicPrefix = "/uploads";
        @Min(1)
        private int maxMb = 5;
    }

    /** 安卓端更新发布目录：只读清单与 APK，不经过 UPLOAD_DIR 静态映射。 */
    @Data
    public static class AndroidUpdate {
        @NotBlank(message = "ANDROID_UPDATE_DIR 不能为空")
        private String dir = "./data/android-releases";
    }
}
