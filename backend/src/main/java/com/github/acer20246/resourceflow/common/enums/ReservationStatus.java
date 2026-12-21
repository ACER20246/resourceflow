package com.github.acer20246.resourceflow.common.enums;

import com.github.acer20246.resourceflow.common.exception.BusinessException;

import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 预约状态机。
 *
 * <pre>{@code
 * CONFIRMED -> CANCELLED / COMPLETED / EXPIRED
 * CANCELLED / COMPLETED / EXPIRED 为终态，不可再流转
 * }</pre>
 */
public enum ReservationStatus {

    /** 已确认：正常生效的预约，占用名额。 */
    CONFIRMED,

    /** 已取消：用户或管理员主动取消，名额已回补。 */
    CANCELLED,

    /** 已完成：时段正常结束，名额不再回补。 */
    COMPLETED,

    /** 已失效：时段开始后超过签到时限仍未签到，名额已回补。 */
    EXPIRED;

    private static final Map<ReservationStatus, Set<ReservationStatus>> TRANSITIONS = Map.of(
            CONFIRMED, Set.of(CANCELLED, COMPLETED, EXPIRED),
            CANCELLED, Set.of(),
            COMPLETED, Set.of(),
            EXPIRED, Set.of()
    );

    /** 占用名额、参与时间重叠校验的状态。 */
    private static final Set<String> OCCUPYING_STATUS_NAMES = Set.of(CONFIRMED.name());

    /**
     * 判断当前状态是否允许流转到目标状态。
     *
     * @param target 目标状态，可以为 {@code null}
     * @return 状态机允许该流转时返回 {@code true}；目标为空或为终态时返回 {@code false}
     */
    public boolean canTransitTo(ReservationStatus target) {
        if (target == null) {
            return false;
        }
        return TRANSITIONS.getOrDefault(this, Set.of()).contains(target);
    }

    /**
     * 判断该状态是否占用时段名额。
     *
     * @return 仅 {@code CONFIRMED} 返回 {@code true}
     */
    public boolean isOccupying() {
        return this == CONFIRMED;
    }

    /**
     * 判断该状态是否为终态。
     *
     * @return 不存在任何允许的后续流转时返回 {@code true}
     */
    public boolean isTerminal() {
        return TRANSITIONS.getOrDefault(this, Set.of()).isEmpty();
    }

    /**
     * 判断流转到该状态时是否需要回补时段名额。
     *
     * @return {@code CANCELLED} 或 {@code EXPIRED} 返回 {@code true}；{@code COMPLETED} 等状态返回 {@code false}
     */
    public boolean releasesCapacity() {
        return this == CANCELLED || this == EXPIRED;
    }

    /**
     * 获取占用名额、参与时间重叠校验的状态名称集合。
     *
     * @return 不可变状态名集合，供 SQL 的 {@code IN} 条件使用
     */
    public static Set<String> occupyingNames() {
        return OCCUPYING_STATUS_NAMES;
    }

    /**
     * 将字符串解析为预约状态，忽略大小写和首尾空白。
     *
     * @param value 预约状态名称
     * @return 对应的预约状态
     * @throws BusinessException 当值为空或不是合法预约状态时抛出
     */
    public static ReservationStatus of(String value) {
        if (value == null || value.isBlank()) {
            throw new BusinessException("预约状态不能为空");
        }
        try {
            return valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new BusinessException("非法的预约状态: " + value);
        }
    }
}