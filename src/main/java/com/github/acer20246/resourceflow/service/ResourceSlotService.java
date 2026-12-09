package com.github.acer20246.resourceflow.service;

import com.github.acer20246.resourceflow.common.enums.Status;
import com.github.acer20246.resourceflow.common.result.PageResult;
import com.github.acer20246.resourceflow.dto.ResourceSlotDTO;
import com.github.acer20246.resourceflow.dto.ResourceSlotPageDTO;
import com.github.acer20246.resourceflow.entity.ResourceSlot;
import com.github.acer20246.resourceflow.vo.ResourceSlotVO;
import com.github.acer20246.resourceflow.vo.SlotVO;

import java.time.LocalDate;

/**
 * 研修室时间段服务。
 *
 * <p>提供管理端的分页查询和用户端的按日查询两类能力。</p>
 */
public interface ResourceSlotService {

    /**
     * 分页查询时间段，供管理端维护使用。
     *
     * @param pageDTO 查询条件，字段为空表示不参与过滤
     * @return 时间段分页结果
     */
    PageResult<ResourceSlotVO> getSlots(ResourceSlotPageDTO pageDTO);

    /**
     * 查询指定研修室某一天的全部时间段。
     *
     * @param resourceId 研修室 ID
     * @param date       预约日期
     * @return 该研修室当天的时段视图
     */
    SlotVO getSlotsByResourceIdAndDate(Long resourceId, LocalDate date);

    /**
     * 为指定研修室添加新的时间段。
     *
     * @param resourceId 研修室 ID
     * @param slotDTO 时间段信息
     * @return 新增的时间段视图
     */
    ResourceSlotVO addResourceSlot(Long resourceId, ResourceSlotDTO slotDTO);

    /**
     * 修改指定时间段的状态。
     *
     * <p>启用时按当前占用情况落为 AVAILABLE 或 FULL；状态未变化直接返回，更新使用乐观锁。</p>
     *
     * @param slotId 时间段 ID
     * @param status 新状态，不能为空
     * @return 修改后的时间段视图
     */
    ResourceSlotVO changeStatus(Long slotId, Status status);

    /**
     * 批量收敛已结束的时段为 EXPIRED（不改动 reserved_count，也不覆盖管理员手动 DISABLED 的时段）。
     * @return 影响行数
     */
    int expireResourceSlots();


    /**
     * 按配置模板为所有已启用研修室生成未来某天的时间段。
     *
     * @return 生成的时间段数量
     */
    int generateResourceSlots();
}
