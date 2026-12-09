package com.github.acer20246.resourceflow.vo;

import com.github.acer20246.resourceflow.common.enums.ReservationStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * 预约详情视图。
 *
 * <p>把时间段信息（日期、开始与结束时间）连同预约状态一起平铺返回，
 * 前端不需要再单独查询时间段。</p>
 */
@Schema(description = "预约详情")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReservationVO {
    /** 预约 ID */
    private Long reservationId;
    /** 预约人用户 ID */
    private Long userId;
    /** 预约人学号 */
    private String studentNumber;
    /** 预约人用户名 */
    private String username;
    /** 研修室 ID */
    private Long resourceId;
    /** 研修室名称 */
    private String resourceName;
    /** 时间段 ID */
    private Long slotId;
    /** 预约日期 */
    private LocalDate slotDate;
    /** 时间段开始时间 */
    private LocalTime startTime;
    /** 时间段结束时间 */
    private LocalTime endTime;
    @Schema(description = "预约状态")
    private ReservationStatus status;
    /** 预约备注 */
    private String remark;
    /** 取消原因，仅已取消的预约有值 */
    private String cancelReason;
    /** 预约创建时间 */
    private LocalDateTime createdAt;
    /** 预约确认时间 */
    private LocalDateTime confirmedAt;
    /** 预约取消时间 */
    private LocalDateTime cancelledAt;
    /** 预约完成时间 */
    private LocalDateTime completedAt;
    /** 预约过期时间 */
    private LocalDateTime expiredAt;
    /** 实际签到时间 */
    private LocalDateTime checkedInAt;
    /** 签到截止时间，超过后预约可能被置为过期 */
    private LocalDateTime checkinDeadline;
    /** 当前是否允许签到，由预约状态和签到时间窗共同决定 */
    private boolean canCheckIn;
}
