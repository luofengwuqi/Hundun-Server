package com.hundun.server.admin.dto;

import com.hundun.server.service.ServiceEntryType;

import java.util.List;

/** 新增服务：code 由后端按「分类 + 该类最大序号」自动生成，前端只选分类。 */
public record ServiceCreateRequest(
        String category,
        String name,
        String description,
        String url,
        String lanUrl,
        ServiceEntryType entryType,
        String icon,
        List<String> visibleIdentities,
        String status,
        Integer sortOrder
) {
}
