package com.github.acer20246.resourceflow.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.util.List;

/**
 * 某研修室某一天的可预约时段视图。
 *
 * <p>内嵌 {@link ResourceSlotVO} 列表，供前端按时段渲染可预约状态。</p>
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class SlotVO {
    /** 研修室 ID */
    private Long resourceId;
    /** 查询的预约日期 */
    private LocalDate slotDate;
    /** 当天的全部时间段，按开始时间升序 */
    private List<ResourceSlotVO> slots;
}
