package com.github.acer20246.resourceflow.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Locale;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ResourceSlotDTO {
    private LocalDate slotDate;
    private LocalTime startTime;
    private LocalTime endTime;
    /**
     * 兼容未来多座区扩展的预留字段。
     *
     * <p>当前产品边界为“单时段排他独占”，全链路固定为 1；接口层会忽略缺省值并拒绝非 1 的入参。</p>
     */
    private Integer bookingCapacity;
}
