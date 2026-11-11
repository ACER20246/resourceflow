package com.github.acer20246.resourceflow.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class WaitlistDTO {
    private Long slotId;
    private String requestId;
}
