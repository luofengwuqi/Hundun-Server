package com.hundun.server.admin;

import com.hundun.server.common.ApiResponse;
import com.hundun.server.common.CurrentUser;
import com.hundun.server.common.RequestUtil;
import com.hundun.server.service.ServiceHelpService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/admin/service-help")
public class AdminServiceHelpController {

    private final ServiceHelpService helpService;
    private final RequestUtil requestUtil;

    public AdminServiceHelpController(ServiceHelpService helpService, RequestUtil requestUtil) {
        this.helpService = helpService;
        this.requestUtil = requestUtil;
    }

    @GetMapping
    public ApiResponse<List<ServiceHelpService.Settings>> settings() {
        CurrentUser.requireAdmin();
        return ApiResponse.ok(helpService.settings());
    }

    @PutMapping(path = "/{id}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<ServiceHelpService.Settings> save(@PathVariable long id, @RequestParam boolean enabled,
                                                         @RequestParam(required = false) MultipartFile file,
                                                         HttpServletRequest request) {
        CurrentUser.Context actor = CurrentUser.requireAdmin();
        return ApiResponse.ok(helpService.save(id, enabled, file, actor, requestUtil.clientIp(request)));
    }
}
