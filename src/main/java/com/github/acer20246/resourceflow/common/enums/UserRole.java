package com.github.acer20246.resourceflow.common.enums;

import com.github.acer20246.resourceflow.common.exception.BusinessException;

import java.util.Locale;

/**
 * 用户角色枚举。
 */
public enum UserRole {
    USER,
    ADMIN;

    public static UserRole of(String value) {
        if (value == null || value.isBlank()) {
            throw new BusinessException("用户角色不能为空", ErrorCode.BAD_REQUEST);
        }
        try {
            return valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new BusinessException("非法的用户角色: " + value, ErrorCode.BAD_REQUEST);
        }
    }
}
