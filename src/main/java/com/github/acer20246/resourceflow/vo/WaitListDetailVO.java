package com.github.acer20246.resourceflow.vo;

import com.github.acer20246.resourceflow.common.enums.WaitlistStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * 候补记录的详细信息视图，包含候补时间段和排队信息。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class WaitListDetailVO {
    /** 候补记录 ID */
    private Long waitlistId;
    /** 候补人用户 ID */
    private Long userId;
    /** 候补人学号 */
    private String studentNumber;
    /** 候补人用户名 */
    private String username;
    /** 候补时间段 ID */
    private Long slotId;
    /** 候补时间段所属日期 */
    private LocalDate slotDate;
    /** 时间段开始时间 */
    private LocalTime startTime;
    /** 时间段结束时间 */
    private LocalTime endTime;
    /** 研修室名称 */
    private String resourceName;
    /** 客户端幂等请求号 */
    private String requestId;
    /** 研修室 ID */
    private Long resourceId;
    /** 该时间段内的候补序号，从 1 开始 */
    private Integer queueNo;
    /** 候补状态：WAITING、PROMOTED、CANCELLED 或 EXPIRED */
    private WaitlistStatus status;
    /** 加入候补的时间 */
    private LocalDateTime createdAt;
    /** 候补被提升为预约的时间 */
    private LocalDateTime promotedAt;
    /** 候补被取消的时间 */
    private LocalDateTime cancelledAt;
    /** 最后更新时间 */
    private LocalDateTime updatedAt;
}
