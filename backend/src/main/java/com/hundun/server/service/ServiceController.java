package com.hundun.server.service;

import com.hundun.server.common.ApiResponse;
import com.hundun.server.common.BusinessException;
import com.hundun.server.common.CurrentUser;
import com.hundun.server.common.ErrorCode;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 服务目录：只返回当前用户可见的服务，按 sort_order 升序。 */
@RestController
@RequestMapping("/api")
public class ServiceController {

    private final ServiceCatalogService catalogService;
    private final ServiceEntryService entryService;

    public ServiceController(ServiceCatalogService catalogService, ServiceEntryService entryService) {
        this.catalogService = catalogService;
        this.entryService = entryService;
    }

    @GetMapping("/services")
    public ApiResponse<List<ServiceView>> services() {
        return ApiResponse.ok(catalogService.visibleFor(CurrentUser.require()));
    }

    /** 按服务取入口（D018）；code 为空时按 404 处理，避免落到全表查询。 */
    @GetMapping("/services/{code}/entry")
    public ApiResponse<ServiceEntryService.ServiceEntry> entry(@PathVariable(required = false) String code) {
        if (code == null || code.isBlank()) {
            throw new BusinessException(ErrorCode.NOT_FOUND);
        }
        return ApiResponse.ok(entryService.entry(code, CurrentUser.require()));
    }
}
