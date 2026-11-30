package com.github.acer20246.resourceflow.vo;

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
      private Integer bookingCapacity;
      private Integer reservedCount;
      private Integer version;
      private String status;
}
