package com.hundun.server.admin.dto;

import java.time.LocalDateTime;

/** 邀请码行：含已用次数与过期时间，前端自己判断"已用尽/已过期"。 */
public record InviteCodeView(
        long id,
        String code,
        String presetIdentities,
        int maxUses,
        int usedCount,
        LocalDateTime expiresAt,
        Long createdBy,
        LocalDateTime createdAt
) {
}
