package com.github.acer20246.resourceflow.common.enums;

import com.github.acer20246.resourceflow.common.exception.BusinessException;

import java.util.Locale;

/**
 * 候补状态枚举，表示用户排队、晋级及结束后的状态。
 */
public enum WaitlistStatus {
    /** 排队中：等待时段释放名额。 */
    WAITING,
    /** 已晋级：已从候补转为正式预约。 */
    PROMOTED,
    /** 已取消：用户主动退出候补。 */
    CANCELLED,
    /** 已过期：超过有效期未晋级。 */
    EXPIRED;

    /**
     * 将字符串解析为候补状态，忽略大小写和首尾空白。
     *
     * @param value 候补状态名称
     * @return 对应的候补状态
     * @throws BusinessException 当值为空或不是合法候补状态时抛出
     */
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
