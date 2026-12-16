package com.hundun.server.about.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

/** PATCH 只改排序与显示状态（上移下移、显示开关）。 */
public record AboutPatchRequest(Integer sortOrder, @Min(0) @Max(1) Integer visible) {
}
