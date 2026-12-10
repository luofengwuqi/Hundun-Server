package com.hundun.server.post;

import com.hundun.server.common.BusinessException;
import com.hundun.server.common.ErrorCode;

import java.util.Arrays;

/** 内容类型。取值固定，前端第五屏按这三个 key 取数。 */
public enum PostType {

    ANNOUNCEMENT,
    THOUGHT,
    LOG;

    /** 公告与日志必须有标题；碎碎念不能有标题。 */
    public boolean requiresTitle() {
        return this == ANNOUNCEMENT || this == LOG;
    }

    public static PostType parse(String value) {
        if (value == null || value.isBlank()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "type 不能为空");
        }
        String normalized = value.trim().toUpperCase();
        return Arrays.stream(values())
                .filter(type -> type.name().equals(normalized))
                .findFirst()
                .orElseThrow(() -> new BusinessException(ErrorCode.BAD_REQUEST, "未知内容类型：" + value));
    }
}
