package com.github.acer20246.resourceflow.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

@ConfigurationProperties(prefix = "resourceflow.slot")
@Component
@Data
public class SlotAutoProperties {
    private int advanceDays;
    private int defaultCapacity;
    private List<TimeSlice> templates = new ArrayList<>();

    @Data
    public static class TimeSlice {
        private LocalTime start;
        private LocalTime end;
    }
}
