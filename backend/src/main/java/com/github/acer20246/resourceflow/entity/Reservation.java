package com.github.acer20246.resourceflow.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.github.acer20246.resourceflow.common.enums.ReservationStatus;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 预约记录实体，对应 {@code reservation} 表。
 *
 * <p>一条记录表示用户对某个时间段的一次预约；状态按
 * CONFIRMED/CANCELLED/COMPLETED/EXPIRED 流转。{@code source_waitlist_id} 唯一，
 * 确保同一条候补至多递补生成一笔预约。</p>
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Reservation {
    /** 预约 ID，数据库自增主键 */
    @TableId(value = "reservation_id", type = IdType.AUTO)
    private Long reservationId;
    /** 预约用户 ID */
    private Long userId;
    /** 预约的时间段 ID */
    private Long slotId;
    /** 递补来源候补记录 ID，直接预约时为 null，且全局唯一 */
    private Long sourceWaitlistId;
    /** 客户端幂等请求号，与用户 ID 组成唯一键，防止重复提交 */
    private String requestId;
    /**
     * 活跃预约唯一键：仅在 CONFIRMED 时存 slot_id，其余状态为 NULL。
     * 唯一索引 uk_reservations_active_key 由此在物理层保证同一时段最多 1 笔有效预约。
     */
    private String activeKey;
    /** 预约备注 */
    private String remark;
    /** 预约状态：CONFIRMED/CANCELLED/COMPLETED/EXPIRED */
    private ReservationStatus status;
    /** 预约创建时间 */
    private LocalDateTime createdAt;
    /** 取消时间，未取消时为 null */
    private LocalDateTime cancelledAt;
    /** 完成时间，未完成时为 null */
    private LocalDateTime completedAt;
    /** 最后更新时间 */
    private LocalDateTime updatedAt;
    /** 失效时间（如未签到过期），未失效时为 null */
    private LocalDateTime expiredAt;
    /** 实际签到时间，未签到时为 null */
    private LocalDateTime checkedInAt;
}
