package com.hundun.server.service;

import com.hundun.server.common.ApiResponse;
import com.hundun.server.common.CurrentUser;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 服务目录：只返回当前用户可见的服务，按 sort_order 升序。 */
@RestController
@RequestMapping("/api")
public class ServiceController {

    private final ServiceCatalogService catalogService;

    public ServiceController(ServiceCatalogService catalogService) {
        this.catalogService = catalogService;
    }

    @GetMapping("/services")
    public ApiResponse<List<ServiceView>> services() {
        return ApiResponse.ok(catalogService.visibleFor(CurrentUser.require()));
    }
}
