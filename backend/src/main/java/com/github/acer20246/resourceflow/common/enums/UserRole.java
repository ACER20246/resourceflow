package com.github.acer20246.resourceflow.common.enums;

import com.github.acer20246.resourceflow.common.exception.BusinessException;

import java.util.Locale;

/**
 * 用户角色枚举，用于控制接口访问权限。
 */
public enum UserRole {
    /** 普通用户。 */
    USER,
    /** 管理员，可访问管理端接口。 */
    ADMIN;

    /**
     * 将字符串解析为用户角色，忽略大小写和首尾空白。
     *
     * @param value 角色名称，{@code USER} 或 {@code ADMIN}
     * @return 对应的用户角色
     * @throws BusinessException 当值为空或不是合法角色名称时抛出
     */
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
