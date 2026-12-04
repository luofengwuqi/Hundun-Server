package com.hundun.server.user;

import com.hundun.server.common.BusinessException;
import com.hundun.server.common.ErrorCode;

import java.util.Arrays;
import java.util.List;
import java.util.Set;

/**
 * 身份类型。取值固定为 ADMIN / FRIEND / ENGINEER / GUEST（IMPLEMENTATION §3）。
 * 权限不压在 users.status，一人可有多身份（D003）。
 */
public enum IdentityType {

    ADMIN,
    FRIEND,
    ENGINEER,
    GUEST;

    /** 各身份默认可访问的服务分类（IMPLEMENTATION §6）。A 类仅 ADMIN，后续仍会再兜一层。 */
    public Set<String> defaultCategories() {
        return switch (this) {
            case ADMIN -> Set.of("A", "S", "O", "F");
            case FRIEND -> Set.of("F");
            case ENGINEER -> Set.of("S");
            case GUEST -> Set.of("O");
        };
    }

    /** 宽松解析：库里出现未知身份时返回 null 而不是让请求 500。 */
    public static IdentityType fromNameOrNull(String value) {
        if (value == null) {
            return null;
        }
        String normalized = value.trim().toUpperCase();
        return Arrays.stream(values())
                .filter(type -> type.name().equals(normalized))
                .findFirst()
                .orElse(null);
    }

    public static IdentityType parse(String value) {
        if (value == null || value.isBlank()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "身份不能为空");
        }
        String normalized = value.trim().toUpperCase();
        return Arrays.stream(values())
                .filter(type -> type.name().equals(normalized))
                .findFirst()
                .orElseThrow(() -> new BusinessException(ErrorCode.BAD_REQUEST, "未知身份：" + value));
    }

    /** 把逗号分隔的预设身份串解析为去重后的类型列表；预设串为空或含未知项即视为邀请码数据异常（409）。 */
    public static List<IdentityType> parsePreset(String presetIdentities) {
        if (presetIdentities == null || presetIdentities.isBlank()) {
            throw new BusinessException(ErrorCode.CONFLICT, "邀请码未预设身份");
        }
        try {
            return Arrays.stream(presetIdentities.split(","))
                    .map(String::trim)
                    .filter(item -> !item.isEmpty())
                    .map(item -> item.toUpperCase())
                    .map(IdentityType::valueOf)
                    .distinct()
                    .toList();
        } catch (IllegalArgumentException ex) {
            throw new BusinessException(ErrorCode.CONFLICT, "邀请码预设身份异常");
        }
    }
}
