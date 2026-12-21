package com.github.acer20246.resourceflow.common.enums;

import com.github.acer20246.resourceflow.common.exception.BusinessException;

import java.util.Locale;

/**
 * 研修室时段状态枚举。
 */
public enum ResourceSlotStatus {
    /** 可预约：时段未结束，且仍有剩余名额。 */
    AVAILABLE,
    /** 已约满：时段未结束，但已无剩余名额。 */
    FULL,
    /** 已禁用：时段已停用。 */
    DISABLED,
    /** 已过期：时段已过期。 */
    EXPIRED;

    /**
     * 将字符串解析为时段状态，忽略大小写和首尾空白。
     *
     * @param value 时段状态名称
     * @return 对应的时段状态
     * @throws BusinessException 当值为空或不是合法时段状态时抛出
     */
    public static ResourceSlotStatus of(String value) {
        if (value == null || value.isBlank()) {
            throw new BusinessException("时段状态不能为空", ErrorCode.BAD_REQUEST);
        }
        try {
            return valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new BusinessException("非法的时段状态: " + value, ErrorCode.BAD_REQUEST);
        }
    }
}
