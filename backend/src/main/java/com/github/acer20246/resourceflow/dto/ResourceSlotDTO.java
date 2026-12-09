package com.github.acer20246.resourceflow.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalTime;

/**
 * 创建资源时间段的请求参数。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ResourceSlotDTO {
    /** 时间段所属日期，必填，格式 yyyy-MM-dd */
    @NotNull(message = "预约日期不能为空")
    private LocalDate slotDate;
    /** 开始时间，必填，格式 HH:mm:ss */
    @NotNull(message = "开始时间不能为空")
    private LocalTime startTime;
    /** 结束时间，必填，格式 HH:mm:ss，且必须晚于开始时间 */
    @NotNull(message = "结束时间不能为空")
    private LocalTime endTime;
    /**
     * 兼容未来多座区扩展的预留字段。
     *
     * <p>当前为单时段排他独占，固定为 1；缺省时按 1 处理，非 1 的入参会被拒绝。</p>
     */
    @Min(value = 1, message = "bookingCapacity 必须为 1")
    @Max(value = 1, message = "bookingCapacity 必须为 1")
    private Integer bookingCapacity;

    /**
     * 校验时间段区间是否合法。
     *
     * @return 任一时间缺失或结束时间晚于开始时间时返回 true
     */
    @AssertTrue(message = "结束时间必须晚于开始时间")
    public boolean isTimeRangeValid() {
        if (startTime == null || endTime == null) {
            return true;
        }
        return endTime.isAfter(startTime);
    }
}
