package com.github.acer20246.resourceflow.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 时段自动生成配置，绑定 {@code resourceflow.slot} 前缀下的参数。
 */
@ConfigurationProperties(prefix = "resourceflow.slot")
@Component
@Data
public class SlotAutoProperties {
    /** 提前生成时段的天数。 */
    private int advanceDays;
    /** 每日时段的生成模板。 */
    private List<TimeSlice> templates = new ArrayList<>();

    /**
     * 单个时段的起止时间模板。
     */
    @Data
    public static class TimeSlice {
        /** 时段开始时间。 */
        private LocalTime start;
        /** 时段结束时间。 */
        private LocalTime end;
    }
}
