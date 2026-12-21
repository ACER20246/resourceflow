package com.github.acer20246.resourceflow.common.enums;

import com.github.acer20246.resourceflow.common.exception.BusinessException;

import java.util.Locale;

/**
 * 通用启停状态枚举，适用于用户、资源等需要逻辑删除或禁用的实体。
 */
public enum Status {
    /** 已启用。 */
    ENABLED,
    /** 已禁用。 */
    DISABLED;

    /**
     * 将字符串解析为启停状态，忽略大小写和首尾空白。
     *
     * @param value 状态名称，{@code ENABLED} 或 {@code DISABLED}
     * @return 对应的启停状态
     * @throws BusinessException 当值为空或不是合法状态名称时抛出
     */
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
