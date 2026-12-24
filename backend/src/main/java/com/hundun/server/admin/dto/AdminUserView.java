package com.hundun.server.admin.dto;

import java.time.LocalDateTime;
import java.util.List;

/** 管理页里的用户行：只给渲染与操作需要的字段，不暴露 password_hash。 */
public record AdminUserView(
        long id,
        String username,
        String email,
        String phone,
        int status,
        List<String> identities,
        LocalDateTime createdAt,
        LocalDateTime lastLoginAt
) {
}
