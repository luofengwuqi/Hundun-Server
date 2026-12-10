package com.hundun.server.admin.dto;

import java.time.LocalDateTime;
import java.util.List;

/** 新建邀请码：预设身份 + 可用次数 + 过期时间（可空，空即永久）。 */
public record InviteCodeCreateRequest(
        List<String> presetIdentities,
        Integer maxUses,
        LocalDateTime expiresAt
) {
}
