package com.hundun.server.license;

import com.hundun.server.common.RateLimiter;
import com.hundun.server.common.RequestUtil;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;
import java.util.regex.Pattern;

@RestController
public class ActivationController {

    public static final String ACTIVATE = "/api/v1/activate";
    public static final String HEALTH = "/api/v1/health";
    private static final Pattern DEVICE = Pattern.compile("[0-9a-f]{32}");
    private static final Logger LOG = LoggerFactory.getLogger(ActivationController.class);

    private final SoftwareActivationService activation;
    private final ActivationSigner signer;
    private final RateLimiter limiter;
    private final RequestUtil requestUtil;

    ActivationController(SoftwareActivationService activation, ActivationSigner signer,
                         RateLimiter limiter, RequestUtil requestUtil) {
        this.activation = activation;
        this.signer = signer;
        this.limiter = limiter;
        this.requestUtil = requestUtil;
    }

    record ActivationRequest(String code, String device, String app, String platform) {
    }

    @GetMapping(HEALTH)
    public ResponseEntity<?> health() {
        return signer.ready()
                ? reply(200, Map.of("ok", true, "product", ActivationSigner.PRODUCT, "proto", ActivationSigner.PROTOCOL))
                : serverError();
    }

    @PostMapping(ACTIVATE)
    public ResponseEntity<?> activate(@RequestBody ActivationRequest request, HttpServletRequest http) {
        String code = ActivationCodes.canonical(request.code());
        if (code == null || request.device() == null || !DEVICE.matcher(request.device()).matches()
                || request.app() == null || request.app().isBlank() || request.app().length() > 64
                || !"android".equals(request.platform())) {
            return badRequest();
        }
        if (!limiter.tryAcquire("software-activation:ip:" + requestUtil.clientIp(http), 30, 60)) {
            return error(429, "rate_limited", "尝试过于频繁，请稍后再试");
        }
        if (!signer.ready()) return serverError();
        SoftwareActivationService.Certificate result = activation.activate(code, request.device());
        return reply(200, Map.of("ok", true, "license", result.license(),
                "bound_at", result.boundAt().toString(), "message", "激活成功"));
    }

    @ExceptionHandler(SoftwareActivationService.ActivationRejected.class)
    ResponseEntity<?> rejected(SoftwareActivationService.ActivationRejected ex) {
        return switch (ex.reason) {
            case INVALID_CODE -> error(404, "invalid_code", "激活码不存在，请核对后重试");
            case CODE_REVOKED -> error(403, "code_revoked", "该激活码已被停用");
            case DEVICE_MISMATCH -> error(409, "device_mismatch", "该激活码已绑定其他设备，请联系管理员");
        };
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<?> badRequest() {
        return error(400, "bad_request", "激活参数格式不正确");
    }

    @ExceptionHandler(RuntimeException.class)
    ResponseEntity<?> failed(RuntimeException ex) {
        LOG.error("Software activation failed type={}", ex.getClass().getSimpleName());
        return serverError();
    }

    private static ResponseEntity<?> serverError() {
        return error(500, "server_error", "服务器暂时不可用，请稍后再试");
    }

    private static ResponseEntity<?> error(int status, String code, String message) {
        return reply(status, Map.of("ok", false, "error", code, "message", message));
    }

    private static ResponseEntity<?> reply(int status, Map<String, ?> body) {
        return ResponseEntity.status(status).cacheControl(CacheControl.noStore()).body(body);
    }
}
