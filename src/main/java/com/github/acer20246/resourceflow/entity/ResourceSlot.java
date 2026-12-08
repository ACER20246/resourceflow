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
import java.util.Date;

@Data
@NoArgsConstructor
@AllArgsConstructor
/*
 记录某个研修室在某个日期的具体可预约时间段，
 例如“2026-10-08 09:00 至 10:00”。它是系统控制预约库存和防超卖的核心表。
 */
public class ResourceSlot {
    @TableId(value = "slot_id", type = IdType.AUTO)
    private Long slotId;
    //时间段Id
    private Long resourceId;
    //研修室ID
    private LocalTime startTime;
    private LocalTime endTime;
    private LocalDate slotDate;
    //预约日期
    //兼容未来多座区扩展的预留字段，当前全链路固定为 1（单时段排他独占）
    private Integer bookingCapacity;
    //当前已确定预约数量
    private Integer reservedCount;
    private Integer version;
    private ResourceSlotStatus status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
