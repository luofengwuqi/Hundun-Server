package com.hundun.server.admin.dto;

/** 单个服务的个人覆盖：allow=true 单独开通，false 单独关闭。 */
public record ServiceGrantRequest(Long serviceId, Boolean allow) {
}
