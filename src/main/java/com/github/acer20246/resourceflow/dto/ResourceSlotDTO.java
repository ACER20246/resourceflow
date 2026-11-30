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
    private Integer bookingCapacity;
}
