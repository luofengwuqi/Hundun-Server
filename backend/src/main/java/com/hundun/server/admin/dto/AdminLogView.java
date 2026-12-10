package com.hundun.server.admin.dto;

import java.time.LocalDateTime;

/** 管理日志行。 */
public record AdminLogView(
        long id,
        String actorName,
        String action,
        String target,
        String detail,
        String ip,
        int ok,
        LocalDateTime createdAt
) {
}
