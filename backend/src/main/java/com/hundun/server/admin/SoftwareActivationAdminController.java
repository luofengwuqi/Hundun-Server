package com.hundun.server.admin;

import com.hundun.server.admin.dto.PageResult;
import com.hundun.server.common.ApiResponse;
import com.hundun.server.common.BusinessException;
import com.hundun.server.common.CurrentUser;
import com.hundun.server.common.ErrorCode;
import com.hundun.server.common.RequestUtil;
import com.hundun.server.license.SoftwareActivationService;
import com.hundun.server.license.SoftwareActivationService.CodeView;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/software-activation-codes")
public class SoftwareActivationAdminController {

    private final SoftwareActivationService service;
    private final RequestUtil requestUtil;

    SoftwareActivationAdminController(SoftwareActivationService service, RequestUtil requestUtil) {
        this.service = service;
        this.requestUtil = requestUtil;
    }

    record StatusRequest(Boolean enabled) {
    }

    @GetMapping
    public ResponseEntity<ApiResponse<PageResult<CodeView>>> list(@RequestParam(defaultValue = "1") int page,
                                                                @RequestParam(defaultValue = "20") int size) {
        CurrentUser.requireAdmin();
        return privateResponse(service.list(page, size));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<CodeView>> create(HttpServletRequest http) {
        var actor = CurrentUser.requireAdmin();
        return privateResponse(service.create(actor, requestUtil.clientIp(http)));
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<ApiResponse<CodeView>> setStatus(@PathVariable long id,
                                                           @RequestBody StatusRequest request,
                                                           HttpServletRequest http) {
        var actor = CurrentUser.requireAdmin();
        if (request.enabled() == null) throw new BusinessException(ErrorCode.BAD_REQUEST);
        return privateResponse(service.setEnabled(id, request.enabled(), actor, requestUtil.clientIp(http)));
    }

    private static <T> ResponseEntity<ApiResponse<T>> privateResponse(T body) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(ApiResponse.ok(body));
    }
}
