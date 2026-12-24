package com.hundun.server.service;

import com.hundun.server.auth.FileBrowserSsoTarget;
import com.hundun.server.common.BusinessException;
import com.hundun.server.common.CurrentUser;
import com.hundun.server.common.ErrorCode;
import org.springframework.stereotype.Component;

/**
 * 按服务取入口（D018）。不可见与不存在分开：不可见 403 且响应不含服务详情；不存在 404。
 */
@Component
public class ServiceEntryService {

    private final ServiceCatalogService catalogService;
    private final FileBrowserSsoTarget fileBrowserSso;

    public ServiceEntryService(ServiceCatalogService catalogService, FileBrowserSsoTarget fileBrowserSso) {
        this.catalogService = catalogService;
        this.fileBrowserSso = fileBrowserSso;
    }

    public ServiceEntry entry(String code, CurrentUser.Context user) {
        Service service = catalogService.requireVisibleService(code, user);
        if ("preparing".equalsIgnoreCase(service.getStatus())) {
            throw new BusinessException(ErrorCode.CONFLICT, "该服务还在筹备中");
        }
        ServiceEntryType entryType = service.effectiveEntryType();
        String url;
        try {
            url = entryType.requireUrl(service.getUrl(), service.getCategory());
        } catch (BusinessException ex) {
            throw new BusinessException(ErrorCode.CONFLICT, "该服务尚未配置有效入口");
        }
        if (entryType.isPlaceholder(url)) {
            throw new BusinessException(ErrorCode.CONFLICT, "该服务尚未配置有效入口");
        }
        return new ServiceEntry(service.getCode(), url, entryType,
                entryType == ServiceEntryType.EXTERNAL && fileBrowserSso.matches(service.getCode(), url));
    }

    public void requireThoughtAccess(CurrentUser.Context user) {
        requireInternalEntry(ServiceCatalogService.THOUGHT_SERVICE_CODE, "/write", user);
    }

    public void requireHostMonitorAccess(CurrentUser.Context user) {
        requireInternalEntry(ServiceCatalogService.HOST_MONITOR_SERVICE_CODE, "/admin/host-monitor", user);
    }

    private void requireInternalEntry(String code, String path, CurrentUser.Context user) {
        ServiceEntry entry = entry(code, user);
        if (entry.entryType() != ServiceEntryType.INTERNAL || !path.equals(entry.url())) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
    }

    public record ServiceEntry(String code, String url, ServiceEntryType entryType, boolean fileBrowserSso) {
    }
}
