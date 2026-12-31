package com.hundun.server.service;

import com.hundun.server.auth.FileBrowserSsoTarget;
import com.hundun.server.auth.MagpieSsoService;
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
    private final MagpieSsoService magpieSso;

    public ServiceEntryService(ServiceCatalogService catalogService, FileBrowserSsoTarget fileBrowserSso,
                               MagpieSsoService magpieSso) {
        this.catalogService = catalogService;
        this.fileBrowserSso = fileBrowserSso;
        this.magpieSso = magpieSso;
    }

    public ServiceEntry entry(String code, CurrentUser.Context user) {
        return entry(code, user, null);
    }

    public ServiceEntry entry(String code, CurrentUser.Context user, String lanOrigin) {
        Service service = catalogService.requireVisibleService(code, user);
        if ("preparing".equalsIgnoreCase(service.getStatus())) {
            throw new BusinessException(ErrorCode.CONFLICT, "该服务还在筹备中");
        }
        ServiceEntryType entryType = service.effectiveEntryType();
        String url;
        try {
            String configuredUrl = lanOrigin != null && entryType == ServiceEntryType.EXTERNAL
                    && service.getLanUrl() != null && !service.getLanUrl().isBlank()
                    ? service.getLanUrl()
                    : service.getUrl();
            url = entryType.requireUrl(configuredUrl, service.getCategory());
        } catch (BusinessException ex) {
            throw new BusinessException(ErrorCode.CONFLICT, "该服务尚未配置有效入口");
        }
        if (entryType.isPlaceholder(url)) {
            throw new BusinessException(ErrorCode.CONFLICT, "该服务尚未配置有效入口");
        }
        boolean lanMode = lanOrigin != null && entryType == ServiceEntryType.EXTERNAL
                && service.getLanUrl() != null && url.equals(service.getLanUrl());
        if (lanMode && fileBrowserSso.matches(service.getCode(), service.getUrl())) {
            java.net.URI lanFileOrigin = fileBrowserSso.lanBrowserOrigin(lanOrigin);
            if (lanFileOrigin != null) {
                url = lanFileOrigin + "/";
            }
        }
        return new ServiceEntry(service.getCode(), url, entryType,
                entryType == ServiceEntryType.EXTERNAL
                        && (fileBrowserSso.matches(service.getCode(), url)
                            || fileBrowserSso.matchesLan(service.getCode(), url, lanOrigin)),
                lanMode,
                entryType == ServiceEntryType.EXTERNAL && !lanMode && magpieSso.isTarget(service.getCode(), url));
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

    public record ServiceEntry(String code, String url, ServiceEntryType entryType, boolean fileBrowserSso,
                               boolean lanMode, boolean magpieSso) {
    }
}
