package com.hundun.server.admin.dto;

import com.hundun.server.service.Service;
import com.hundun.server.service.ServiceEntryType;

import java.util.List;

public record ServiceAdminView(
        long id,
        String code,
        String category,
        String name,
        String description,
        String url,
        String lanUrl,
        ServiceEntryType entryType,
        String icon,
        List<String> visibleIdentities,
        boolean adminOnly,
        String status,
        int sortOrder
) {
    public static ServiceAdminView of(Service service) {
        return new ServiceAdminView(service.getId(), service.getCode(), service.getCategory(),
                service.getName(), service.getDescription(), service.getUrl(), service.getLanUrl(), service.effectiveEntryType(),
                service.getIcon(), service.visibleIdentityList(), service.isAdminOnly(), service.getStatus(),
                service.getSortOrder());
    }
}
