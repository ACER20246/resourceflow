package com.github.acer20246.resourceflow.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.github.acer20246.resourceflow.common.enums.ReservationStatus;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class Reservation {
    @TableId(value = "reservation_id", type = IdType.AUTO)
    private Long reservationId;
    private Long userId;
    private Long slotId;
    private Long sourceWaitlistId;
    private String requestId;
    /**
     * 活跃预约唯一键：仅在 CONFIRMED 时存 slot_id，其余状态为 NULL。
     * 唯一索引 uk_reservations_active_key 由此在物理层保证同一时段最多 1 笔有效预约。
     */
    private String activeKey;
    private String remark;
    private ReservationStatus status;
    private LocalDateTime createdAt;
    private LocalDateTime cancelledAt;
    private LocalDateTime completedAt;
    private LocalDateTime updatedAt;
    private LocalDateTime expiredAt;
    private LocalDateTime checkedInAt;
}
