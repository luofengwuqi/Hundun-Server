package com.hundun.server.admin.dto;

/** 管理端服务行：比前台多 description / url / sortOrder，少身份推导。 */
public record ServiceAdminView(
        long id,
        String code,
        String category,
        String name,
        String description,
        String url,
        String status,
        int sortOrder
) {
}
