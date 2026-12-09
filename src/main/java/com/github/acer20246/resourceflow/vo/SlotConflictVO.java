package com.github.acer20246.resourceflow.vo;

import com.github.acer20246.resourceflow.common.enums.ReservationStatus;
import lombok.Data;

import java.time.LocalTime;

/**
 * 时间重叠校验命中的冲突预约信息，用于生成可读的冲突提示。
 */
@Data
public class SlotConflictVO {
    /** 冲突预约 ID */
    private Long reservationId;
    /** 冲突预约的当前状态 */
    private ReservationStatus status;
    /** 冲突时间段 ID */
    private Long slotId;
    /** 冲突时间段所属研修室 ID */
    private Long resourceId;
    /** 冲突时间段所属研修室名称 */
    private String resourceName;
    /** 冲突时间段开始时间 */
    private LocalTime startTime;
    /** 冲突时间段结束时间 */
    private LocalTime endTime;
}