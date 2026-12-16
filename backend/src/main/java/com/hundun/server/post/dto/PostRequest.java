package com.hundun.server.post.dto;

import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 新建 / 局部更新共用的请求体。PATCH 时只处理非 null 字段；
 * type 只在新建时生效（更新时传不同的值会被 400 拒掉）。
 */
public record PostRequest(
        @Size(max = 16, message = "内容类型过长") String type,
        @Size(max = 128, message = "标题不能超过 128 字") String title,
        @Size(max = 65535, message = "正文过长") String content,
        @Size(max = 512, message = "封面地址不能超过 512 字符") String coverUrl,
        Boolean pinned,
        @Size(max = 16, message = "内容状态过长") String status,
        LocalDateTime publishedAt,
        @Size(max = 9, message = "碎碎念最多上传 9 张图片")
        List<@Size(max = 512, message = "图片地址不能超过 512 字符") String> imageUrls
) {
}
