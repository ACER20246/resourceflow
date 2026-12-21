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
 * 研修室可预约时间段服务，提供时段查询、创建、启停、批量生成与过期收敛能力。
 *
 * <p>当前业务采用单时段排他独占，每个时段最多存在一笔有效预约。</p>
 */
public interface ResourceSlotService {

    /**
     * 按研修室、日期、起止时间和状态分页查询时间段。
     *
     * @param pageDTO 分页参数与可选筛选条件
     * @return 时段分页结果，记录按日期、开始时间和时段 ID 升序排列
     */
    PageResult<ResourceSlotVO> getSlots(ResourceSlotPageDTO pageDTO);

    /**
     * 查询指定研修室某一天的全部时间段。
     *
     * @param resourceId 研修室资源 ID
     * @param date 查询日期
     * @return 包含研修室 ID、日期及当日时段列表的视图，时段按开始时间升序排列
     */
    SlotVO getSlotsByResourceIdAndDate(Long resourceId, LocalDate date);

    /**
     * 为指定研修室添加可预约时间段。
     *
     * <p>结束时间必须晚于开始时间，且不得与该研修室当日已有时段重叠；
     * {@code bookingCapacity} 缺省或为 {@code 1} 时按单时段独占处理。</p>
     *
     * @param resourceId 研修室资源 ID
     * @param slotDTO 时段日期、开始时间、结束时间及可选容纳人数
     * @return 新建时段的详情视图，初始状态为 {@code AVAILABLE}
     */
    ResourceSlotVO addResourceSlot(Long resourceId, ResourceSlotDTO slotDTO);

    /**
     * 修改时段启用状态，并使用乐观锁防止并发覆盖。
     *
     * <p>启用时根据已预约人数恢复为 {@code AVAILABLE} 或 {@code FULL}；
     * 恢复为可预约后，会在事务提交后清除 Redis 中的时段已满标记。</p>
     *
     * @param slotId 时段 ID
     * @param status 目标启停状态，{@code ENABLED} 表示启用，{@code DISABLED} 表示停用
     * @return 更新后的时段视图；状态未变化时直接返回当前视图且不增加版本号
     */
    ResourceSlotVO changeStatus(Long slotId, Status status);

    /**
     * 批量将已结束的 {@code AVAILABLE} 或 {@code FULL} 时段收敛为 {@code EXPIRED}。
     *
     * <p>不修改已预约人数，也不覆盖已停用的时段。</p>
     *
     * @return 实际更新为过期的时段数量
     */
    int expireResourceSlots();

    /**
     * 按配置模板为所有已启用研修室幂等补齐默认未来窗口内的时段。
     *
     * <p>默认窗口为今天至今天加配置的提前生成天数，起止日期均包含。</p>
     *
     * @return 本次实际新增的时段数量；没有模板或已启用研修室时返回 0
     */
    int generateResourceSlots();

    /**
     * 按配置模板为所有已启用研修室幂等补齐指定日期窗口内的时段。
     *
     * <p>起止日期均包含；开始日期为 {@code null} 时默认今天，结束日期为 {@code null}
     * 时使用配置的默认窗口结束日期。单次最多生成 30 天。</p>
     *
     * @param startDate 窗口开始日期，可为 {@code null}
     * @param endDate 窗口结束日期，可为 {@code null}
     * @return 本次实际新增的时段数量；没有模板或已启用研修室时返回 0
     */
    int generateResourceSlots(LocalDate startDate, LocalDate endDate);
}
