package com.hundun.server.post.dto;

import java.time.LocalDateTime;

/**
 * 新建 / 局部更新共用的请求体。PATCH 时只处理非 null 字段；
 * type 只在新建时生效（更新时传不同的值会被 400 拒掉）。
 */
public record PostRequest(
        String type,
        String title,
        String content,
        String coverUrl,
        Boolean pinned,
        String status,
        LocalDateTime publishedAt
) {
}
