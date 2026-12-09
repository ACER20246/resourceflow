package com.github.acer20246.resourceflow.vo;

import com.github.acer20246.resourceflow.common.enums.WaitlistStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 加入候补后的简要响应视图。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class WaitlistVO {
    /** 候补时间段 ID */
    private Long slotId;
    /** 当前候补状态 */
    private WaitlistStatus status;
    /** 候补记录 ID */
    private Long waitlistId;
    /** 该时间段内的候补序号，从 1 开始 */
    private Integer queueNo;
}
