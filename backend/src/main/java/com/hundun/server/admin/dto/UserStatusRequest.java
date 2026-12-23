package com.hundun.server.admin.dto;

import jakarta.validation.constraints.NotNull;

public record UserStatusRequest(@NotNull(message = "请选择账号状态") Boolean enabled) {
}
