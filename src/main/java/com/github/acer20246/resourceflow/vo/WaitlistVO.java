package com.github.acer20246.resourceflow.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class WaitlistVO {
    private Long slotId;
    private String status;
    private Long waitlistId;
    private Integer queueNo;
}
