package com.hundun.server.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.hundun.server.common.BusinessException;
import com.hundun.server.common.CurrentUser;
import com.hundun.server.common.ErrorCode;
import org.springframework.stereotype.Component;

import java.util.Locale;

/**
 * 按服务取入口（D018）。不可见与不存在分开：不可见 403 且响应不含服务详情；不存在 404。
 */
@Component
public class ServiceEntryService {

    private final ServiceMapper serviceMapper;
    private final ServiceCatalogService catalogService;

    public ServiceEntryService(ServiceMapper serviceMapper, ServiceCatalogService catalogService) {
        this.serviceMapper = serviceMapper;
        this.catalogService = catalogService;
    }

    public ServiceEntry entry(String code, CurrentUser.Context user) {
        Service service = serviceMapper.selectOne(
                new LambdaQueryWrapper<Service>().eq(Service::getCode, code == null ? "" : code.toUpperCase(Locale.ROOT)));
        // 下线等同不存在：不暴露"这里曾经有过一个服务"
        if (service == null || "offline".equalsIgnoreCase(service.getStatus())) {
            throw new BusinessException(ErrorCode.NOT_FOUND);
        }
        if (!catalogService.isVisible(service, user)) {
            // 403 只说「无权访问」，不泄露名称/描述/地址
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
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
        return new ServiceEntry(service.getCode(), url, entryType);
    }

    public record ServiceEntry(String code, String url, ServiceEntryType entryType) {
    }
}
