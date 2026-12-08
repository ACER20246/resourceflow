package com.github.acer20246.resourceflow.vo;

import com.github.acer20246.resourceflow.common.enums.WaitlistStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class WaitListDetailVO {
    private Long waitlistId;
    private Long userId;
    private String studentNumber;
    private String username;
    private Long slotId;
    private LocalDate slotDate;
    private LocalTime startTime;
    private LocalTime endTime;
    private String resourceName;
    // 候补时间段
    private String requestId;
    private Long resourceId;
    // 资源ID
    private Integer queueNo;
    // 该时间段内的候补序号，从 1 开始
    private WaitlistStatus status;
    //描述候补情况
    private LocalDateTime createdAt;
    //加入候补时间
    private LocalDateTime promotedAt;
    // 候补被提升时间
    private LocalDateTime cancelledAt;
    // 候补被取消时间
    private LocalDateTime updatedAt;
    // 最后更新时间
}
