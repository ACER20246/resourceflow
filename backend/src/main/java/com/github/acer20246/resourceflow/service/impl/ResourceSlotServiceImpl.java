package com.github.acer20246.resourceflow.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.acer20246.resourceflow.common.enums.ErrorCode;
import com.github.acer20246.resourceflow.common.enums.ResourceSlotStatus;
import com.github.acer20246.resourceflow.common.enums.Status;
import com.github.acer20246.resourceflow.common.exception.BusinessException;
import com.github.acer20246.resourceflow.common.result.PageResult;
import com.github.acer20246.resourceflow.config.SlotAutoProperties;
import com.github.acer20246.resourceflow.dto.ResourceSlotDTO;
import com.github.acer20246.resourceflow.dto.ResourceSlotPageDTO;
import com.github.acer20246.resourceflow.entity.Resource;
import com.github.acer20246.resourceflow.entity.ResourceSlot;
import com.github.acer20246.resourceflow.mapper.ResourceMapper;
import com.github.acer20246.resourceflow.mapper.ResourceSlotMapper;
import com.github.acer20246.resourceflow.service.ResourceSlotService;
import com.github.acer20246.resourceflow.vo.ResourceSlotVO;
import com.github.acer20246.resourceflow.vo.SlotVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 时间段服务实现。
 *
 * <p>当前实现直接依赖 MyBatis-Plus 的条件构造器完成查询，未引入缓存；
 * 时间段库存的并发扣减由 {@code ResourceSlotMapper#tryOccupy} 在数据库层保证。</p>
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class ResourceSlotServiceImpl implements ResourceSlotService {
    private static final int TASK_BATCH_SIZE = 200;
    /**
     * 当前业务边界为“单时段排他独占”，每个时段只允许 1 笔有效预约。
     * bookingCapacity 字段保留用于兼容未来多座区扩展，现阶段全链路固定为 1。
     */
    private static final int SINGLE_BOOKING_CAPACITY = 1;

    private final ResourceSlotMapper resourceSlotMapper;
    private final ResourceMapper resourceMapper;
    private final SlotAutoProperties properties;
    /**
     * 分页查询时间段。
     *
     * <p>页码和每页条数做了兜底：为空或小于 1 时分别取 1 和 10，避免负数或 0 导致 SQL 异常。</p>
     *
     * @param pageDTO 查询条件
     * @return 时间段分页结果
     */
    @Override
    public PageResult<ResourceSlotVO> getSlots(ResourceSlotPageDTO pageDTO) {
        log.info("获取资源时段: {}", pageDTO);
        long pageNum = pageDTO.getPage() == null || pageDTO.getPage() < 1 ? 1 : pageDTO.getPage();
        long pageSize = pageDTO.getPageSize() == null || pageDTO.getPageSize() < 1 ? 10 : pageDTO.getPageSize();
        Page<ResourceSlot> page = new Page<>(pageNum, pageSize);
        LambdaQueryWrapper<ResourceSlot> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(pageDTO.getResourceId() != null, ResourceSlot::getResourceId, pageDTO.getResourceId())
                .eq(pageDTO.getSlotDate() != null, ResourceSlot::getSlotDate, pageDTO.getSlotDate())
                .ge(pageDTO.getStartTime() != null, ResourceSlot::getStartTime, pageDTO.getStartTime())
                // 时间段结束：小于等于 endTime
                .le(pageDTO.getEndTime() != null, ResourceSlot::getEndTime, pageDTO.getEndTime())
                .eq(pageDTO.getStatus() != null, ResourceSlot::getStatus,
                        pageDTO.getStatus() == null ? null : pageDTO.getStatus().name())
                .orderByAsc(ResourceSlot::getSlotDate, ResourceSlot::getStartTime, ResourceSlot::getSlotId)
        ;
        Page<ResourceSlot> resultPage = resourceSlotMapper.selectPage(page, wrapper);
        List<ResourceSlotVO> voList = resultPage.getRecords().stream()
                .map(this::toVO)
                .toList();
        return new PageResult<>(voList, page.getCurrent(), page.getSize(),page.getTotal());
    }

    /**
     * 查询指定研修室某一天的全部时间段，按开始时间升序返回。
     *
     * @param resourceId 研修室 ID
     * @param date       预约日期
     * @return 该研修室当天的时段视图
     */
    @Override
    public SlotVO getSlotsByResourceIdAndDate(Long resourceId, LocalDate date) {
        log.info("获取资源时段通过资源ID和日期: {}, {}", resourceId, date);
        LambdaQueryWrapper<ResourceSlot> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(ResourceSlot::getResourceId, resourceId)
                .eq(ResourceSlot::getSlotDate, date)
                .orderByAsc(ResourceSlot::getStartTime, ResourceSlot::getSlotId);
        List<ResourceSlotVO> voList = resourceSlotMapper.selectList(wrapper).stream()
                .map(this::toVO)
                .toList();
        return SlotVO.builder()
                .resourceId(resourceId)
                .slotDate(date)
                .slots(voList)
                .build();
    }

    /**
     * 为指定研修室新增时间段。
     *
     * <p>当前业务仅支持单时段排他独占，bookingCapacity 只接受 1；新增前会校验同室同日不存在重叠时段。</p>
     *
     * @param resourceId 研修室 ID
     * @param slotDTO    时间段信息
     * @return 新增的时间段视图
     */
    @Override
    public ResourceSlotVO addResourceSlot(Long resourceId, ResourceSlotDTO slotDTO) {
        log.info("添加资源时段: {}, {}", resourceId, slotDTO);
        if (resourceId == null || slotDTO == null) {
            throw new BusinessException("资源ID或时段信息不能为空", ErrorCode.BAD_REQUEST);
        }
        if (slotDTO.getSlotDate() == null || slotDTO.getStartTime() == null
                || slotDTO.getEndTime() == null) {
            throw new BusinessException("时段信息不完整", ErrorCode.BAD_REQUEST);
        }
        // 单时段排他独占：bookingCapacity 为预留字段，当前只接受 1，缺省时也固定为 1
        if (slotDTO.getBookingCapacity() != null
                && slotDTO.getBookingCapacity() != SINGLE_BOOKING_CAPACITY) {
            throw new BusinessException("当前仅支持单时段排他独占，bookingCapacity 必须为 1",
                    ErrorCode.BAD_REQUEST);
        }
        if (!slotDTO.getEndTime().isAfter(slotDTO.getStartTime())) {
            throw new BusinessException("结束时间必须晚于开始时间", ErrorCode.BAD_REQUEST);
        }
        Resource resource = resourceMapper.selectById(resourceId);
        if (resource == null) {
            throw new BusinessException(ErrorCode.RESOURCE_NOT_FOUND);
        }
        Long overlapCount = resourceSlotMapper.selectCount(new LambdaQueryWrapper<ResourceSlot>()
                .eq(ResourceSlot::getResourceId, resourceId)
                .eq(ResourceSlot::getSlotDate, slotDTO.getSlotDate())
                .lt(ResourceSlot::getStartTime, slotDTO.getEndTime())
                .gt(ResourceSlot::getEndTime, slotDTO.getStartTime()));
        if (overlapCount != null && overlapCount > 0) {
            throw new BusinessException("该研修室当日存在重叠时间段", ErrorCode.RESERVATION_OVERLAP);
        }
        ResourceSlot slot = new ResourceSlot();
        slot.setResourceId(resourceId);
        slot.setSlotDate(slotDTO.getSlotDate());
        slot.setStartTime(slotDTO.getStartTime());
        slot.setEndTime(slotDTO.getEndTime());
        slot.setBookingCapacity(SINGLE_BOOKING_CAPACITY);
        slot.setReservedCount(0);
        slot.setVersion(0);
        slot.setStatus(ResourceSlotStatus.AVAILABLE);
        resourceSlotMapper.insert(slot);
        return toVO(slot);
    }

    /**
     * 修改时间段状态：更新使用乐观锁，版本冲突时抛出并发修改异常。
     *
     * @param slotId 时间段 ID
     * @param status 新状态
     * @return 修改后的时间段视图
     */
    @Override
    public ResourceSlotVO changeStatus(Long slotId, Status status) {
        log.info("修改资源时段状态: {}, {}", slotId, status);
        if (status == null) {
            throw new BusinessException("时段状态不能为空", ErrorCode.BAD_REQUEST);
        }
        ResourceSlot slot = resourceSlotMapper.selectById(slotId);
        if (slot == null) {
            throw new BusinessException(ErrorCode.RESOURCE_SLOT_NOT_FOUND);
        }
        ResourceSlotStatus targetStatus = resolveStatus(status, slot);
        // 状态未变化时直接返回，避免无意义的版本号自增
        if (targetStatus.equals(slot.getStatus())) {
            return toVO(slot);
        }
        int currentVersion = slot.getVersion() == null ? 0 : slot.getVersion();
        // 乐观锁：只有读取到的 version 仍与库中一致时才允许更新
        if (resourceSlotMapper.updateStatusWithVersion(slotId, targetStatus.name(), currentVersion) == 0) {
            log.warn("修改资源时段状态发生并发冲突: slotId={}, version={}", slotId, currentVersion);
            throw new BusinessException(ErrorCode.RESOURCE_SLOT_CONCURRENT_MODIFIED);
        }
        slot.setStatus(targetStatus);
        slot.setVersion(currentVersion + 1);
        return toVO(slot);
    }
    /**
     * 分批将已结束的 AVAILABLE/FULL 时段状态收敛为 EXPIRED。
     *
     * @return 本批处理的时段数量
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public int expireResourceSlots() {
        LocalDateTime now = LocalDateTime.now();
        return resourceSlotMapper.expireResourceSlots(now.toLocalDate(), now.toLocalTime(), TASK_BATCH_SIZE);
    }

    /**
     * 按配置模板为所有已启用研修室批量生成未来某天的时间段。
     *
     * @return 生成的时间段数量
     */
    @Override
    public int generateResourceSlots() {
        List<Long> enabledResourceIds = resourceMapper.selectEnabledResourceIds();
        LocalDate today = LocalDate.now();

        List<ResourceSlot> slots = new ArrayList<>();
        for (Long resourceId : enabledResourceIds) {
                LocalDate targetDate = today.plusDays(properties.getAdvanceDays());
                for (SlotAutoProperties.TimeSlice slice : properties.getTemplates()) {
                    ResourceSlot slot = new ResourceSlot();
                    slot.setResourceId(resourceId);
                    slot.setSlotDate(targetDate);
                    slot.setStartTime(slice.getStart());
                    slot.setEndTime(slice.getEnd());
                    slot.setBookingCapacity(SINGLE_BOOKING_CAPACITY);
                    slot.setStatus(ResourceSlotStatus.AVAILABLE);
                    slots.add(slot);
                }
        }
        if (slots.isEmpty()) {
            return 0;
        }
        return resourceSlotMapper.batchInsert(slots);
    }

    /**
     * 启用时根据当前占用情况恢复为 AVAILABLE/FULL，避免写入数据库中不存在的 ENABLED 状态。
     */
    private ResourceSlotStatus resolveStatus(Status status, ResourceSlot slot) {
        if (status == Status.DISABLED) {
            return ResourceSlotStatus.DISABLED;
        }
        int capacity = slot.getBookingCapacity() == null ? 0 : slot.getBookingCapacity();
        int reserved = slot.getReservedCount() == null ? 0 : slot.getReservedCount();
        return reserved >= capacity ? ResourceSlotStatus.FULL : ResourceSlotStatus.AVAILABLE;
    }

    private ResourceSlotVO toVO(ResourceSlot slot) {
        return ResourceSlotVO.builder()
                .slotId(slot.getSlotId())
                .resourceId(slot.getResourceId())
                .slotDate(slot.getSlotDate())
                .startTime(slot.getStartTime())
                .endTime(slot.getEndTime())
                .bookingCapacity(slot.getBookingCapacity())
                .reservedCount(slot.getReservedCount())
                .version(slot.getVersion())
                .status(slot.getStatus())
                .build();
    }

    /**
     * 按 ID 查询时间段。
     *
     * @param slotId 时间段 ID
     * @return 时间段，不存在时返回 null
     */
    public ResourceSlot getSlotById(Long slotId) {
        log.info("获取资源时段通过时段ID: {}", slotId);
        return resourceSlotMapper.selectById(slotId);
    }
}
