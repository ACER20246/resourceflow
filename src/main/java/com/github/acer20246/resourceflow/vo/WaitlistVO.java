package com.github.acer20246.resourceflow.vo;

import com.github.acer20246.resourceflow.common.enums.WaitlistStatus;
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
    private WaitlistStatus status;
    private Long waitlistId;
    private Integer queueNo;
}
