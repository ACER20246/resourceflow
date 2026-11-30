package com.github.acer20246.resourceflow.common.enums;

import com.github.acer20246.resourceflow.common.exception.BusinessException;

import java.util.Locale;

/**
 * 通用启停状态枚举。
 */
public enum Status {
    ENABLED,
    DISABLED;

    public static Status of(String value) {
        if (value == null || value.isBlank()) {
            throw new BusinessException("状态不能为空", ErrorCode.BAD_REQUEST);
        }
        try {
            return valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new BusinessException("非法的状态: " + value, ErrorCode.BAD_REQUEST);
        }
    }
}
