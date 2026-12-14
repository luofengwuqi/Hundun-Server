package com.hundun.server.about;

import com.hundun.server.common.BusinessException;
import com.hundun.server.common.ErrorCode;

/** 关于屏三类内容的路径枚举；非法 kind 直接 400。 */
public enum AboutKind {
    HONORS,
    WORKS,
    SOCIALS;

    public static AboutKind parse(String value) {
        if (value == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "kind 只能是 honors / works / socials");
        }
        try {
            return valueOf(value.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "kind 只能是 honors / works / socials");
        }
    }
}
