package com.github.acer20246.resourceflow.common.enums;

import com.github.acer20246.resourceflow.common.exception.BusinessException;

import java.util.Locale;

/**
 * 候补状态枚举。
 */
public enum WaitlistStatus {
    WAITING,
    PROMOTED,
    CANCELLED,
    EXPIRED;

    public static WaitlistStatus of(String value) {
        if (value == null || value.isBlank()) {
            throw new BusinessException("候补状态不能为空", ErrorCode.BAD_REQUEST);
        }
        try {
            return valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new BusinessException("非法的候补状态: " + value, ErrorCode.BAD_REQUEST);
        }
    }
}
