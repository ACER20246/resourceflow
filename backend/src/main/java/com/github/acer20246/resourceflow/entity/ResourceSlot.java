package com.github.acer20246.resourceflow.entity;


import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.github.acer20246.resourceflow.common.enums.ResourceSlotStatus;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/** 预约时间段实体（{@code resource_slot} 表）。 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ResourceSlot {
    /** 时间段 ID，数据库自增主键 */
    @TableId(value = "slot_id", type = IdType.AUTO)
    private Long slotId;

    /** 所属研修室 ID */
    private Long resourceId;

    /** 开始时间 */
    private LocalTime startTime;

    /** 结束时间，必须晚于开始时间 */
    private LocalTime endTime;

    /** 预约日期 */
    private LocalDate slotDate;

    /** 时段容量：兼容未来多座区扩展的预留字段，当前固定为 1（单时段排他独占） */
    private Integer bookingCapacity;

    /** 当前已占用名额数，取值 0 到 bookingCapacity */
    private Integer reservedCount;

    /** 乐观锁版本号，每次占用、回补或状态变更时递增 */
    private Integer version;

    /** 时段状态：AVAILABLE/FULL/DISABLED/EXPIRED */
    private ResourceSlotStatus status;

    /** 创建时间 */
    private LocalDateTime createdAt;

    /** 更新时间 */
    private LocalDateTime updatedAt;
}
