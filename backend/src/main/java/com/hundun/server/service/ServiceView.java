package com.hundun.server.service;

/**
 * 对外暴露的服务卡片数据。只含渲染与跳转所需字段。
 * url 以 / 开头 → 前端站内路由；否则 → 新标签打开（IMPLEMENTATION §3.5 / D013）。
 */
public record ServiceView(
        String code,
        String category,
        String name,
        String description,
        String url,
        String status,
        Integer sortOrder
) {

    public static ServiceView of(Service service) {
        return new ServiceView(
                service.getCode(),
                service.getCategory(),
                service.getName(),
                service.getDescription(),
                service.getUrl(),
                service.getStatus(),
                service.getSortOrder()
        );
    }
}
