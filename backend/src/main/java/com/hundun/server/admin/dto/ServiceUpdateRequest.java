package com.hundun.server.admin.dto;

/** 修改服务：code 与 category 不可改，这里只收可改字段（null = 不改）。 */
public record ServiceUpdateRequest(
        String name,
        String description,
        String url,
        String status,
        Integer sortOrder
) {
}
