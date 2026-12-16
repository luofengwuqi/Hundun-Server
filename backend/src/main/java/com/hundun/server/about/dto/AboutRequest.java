package com.hundun.server.about.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

/**
 * 关于屏三类内容共用的请求体。
 * 新建时按 kind 校验必填字段；更新/PATCH 时只处理非 null 字段。
 */
public record AboutRequest(
        @Size(max = 16, message = "年份不能超过 16 字符") String year,
        @Size(max = 255, message = "荣誉内容不能超过 255 字") String text,
        @Size(max = 64, message = "名称不能超过 64 字") String name,
        @Size(max = 64, message = "标签不能超过 64 字") String tag,
        @Size(max = 512, message = "跳转地址不能超过 512 字符") String href,
        @Size(max = 1024, message = "描述不能超过 1024 字") String description,
        @Size(max = 64, message = "标题不能超过 64 字") String title,
        @Size(max = 64, message = "图片说明不能超过 64 字") String alt,
        @Size(max = 512, message = "图标地址不能超过 512 字符") String iconUrl,
        Integer sortOrder,
        @Min(0) @Max(1) Integer visible
) {
}
