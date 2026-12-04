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
        if (service == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND);
        }
        boolean visible = catalogService.visibleFor(user).stream()
                .anyMatch(view -> view.code().equals(service.getCode()));
        if (!visible) {
            // 403 只说「无权访问」，不泄露名称/描述/地址
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
        return new ServiceEntry(service.getCode(), service.getUrl());
    }

    /** 入口响应只含 code 与 url，不携带任何服务详情。 */
    public record ServiceEntry(String code, String url) {
    }
}
