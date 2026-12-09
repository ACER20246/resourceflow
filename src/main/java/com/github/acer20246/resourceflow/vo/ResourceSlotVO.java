package com.github.acer20246.resourceflow.vo;

import com.github.acer20246.resourceflow.common.enums.ResourceSlotStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalTime;
/**
 * 资源时间段的响应视图。
 */
@Builder
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ResourceSlotVO {
      /** 时间段 ID */
      private Long slotId;
      /** 所属研修室 ID */
      private Long resourceId;
      /** 时间段所属日期 */
      private LocalDate slotDate;
      /** 开始时间 */
      private LocalTime startTime;
      /** 结束时间 */
      private LocalTime endTime;
      /** 兼容未来多座区扩展的预留字段，当前固定为 1（单时段排他独占）。 */
      private Integer bookingCapacity;
      /** 当前已预约数量 */
      private Integer reservedCount;
      /** 乐观锁版本号，用于并发更新校验 */
      private Integer version;
      /** 时间段状态：AVAILABLE、FULL、DISABLED 或 EXPIRED */
      private ResourceSlotStatus status;
}
