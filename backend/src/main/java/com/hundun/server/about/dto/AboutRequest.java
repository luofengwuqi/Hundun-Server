package com.hundun.server.about.dto;

/**
 * 关于屏三类内容共用的请求体。
 * 新建时按 kind 校验必填字段；更新/PATCH 时只处理非 null 字段。
 */
public record AboutRequest(
        String year,
        String text,
        String name,
        String tag,
        String href,
        String description,
        String title,
        String alt,
        String iconUrl,
        Integer sortOrder,
        Integer visible
) {
}
