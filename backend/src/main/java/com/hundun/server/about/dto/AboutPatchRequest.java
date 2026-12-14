package com.hundun.server.about.dto;

/** PATCH 只改排序与显示状态（上移下移、显示开关）。 */
public record AboutPatchRequest(Integer sortOrder, Integer visible) {
}
