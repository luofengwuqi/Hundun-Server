package com.hundun.server.service;

/** 对外暴露的服务卡片数据。 */
public record ServiceView(
        String code,
        String category,
        String name,
        String description,
        String url,
        ServiceEntryType entryType,
        String icon,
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
                service.effectiveEntryType(),
                service.getIcon(),
                service.getStatus(),
                service.getSortOrder()
        );
    }
}
