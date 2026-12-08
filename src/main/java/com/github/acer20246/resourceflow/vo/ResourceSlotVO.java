package com.github.acer20246.resourceflow.vo;

import com.github.acer20246.resourceflow.common.enums.ResourceSlotStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalTime;
@Builder
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ResourceSlotVO {
      private Long slotId;
      private Long resourceId;
      private LocalDate slotDate;
      private LocalTime startTime;
      private LocalTime endTime;
      /** 兼容未来多座区扩展的预留字段，当前固定为 1（单时段排他独占）。 */
      private Integer bookingCapacity;
      private Integer reservedCount;
      private Integer version;
      private ResourceSlotStatus status;
}
