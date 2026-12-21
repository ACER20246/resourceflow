package com.github.acer20246.resourceflow.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.acer20246.resourceflow.common.enums.ErrorCode;
import com.github.acer20246.resourceflow.common.enums.ResourceSlotStatus;
import com.github.acer20246.resourceflow.common.enums.Status;
import com.github.acer20246.resourceflow.common.exception.BusinessException;
import com.github.acer20246.resourceflow.common.redis.ReservationKeys;
import com.github.acer20246.resourceflow.common.result.PageResult;
import com.github.acer20246.resourceflow.config.SlotAutoProperties;
import com.github.acer20246.resourceflow.dto.ResourceSlotDTO;
import com.github.acer20246.resourceflow.dto.ResourceSlotPageDTO;
import com.github.acer20246.resourceflow.entity.Resource;
import com.github.acer20246.resourceflow.entity.ResourceSlot;
import com.github.acer20246.resourceflow.mapper.ResourceMapper;
import com.github.acer20246.resourceflow.mapper.ResourceSlotMapper;
import com.github.acer20246.resourceflow.service.ReservationGuard;
import com.github.acer20246.resourceflow.service.ResourceSlotService;
import com.github.acer20246.resourceflow.vo.ResourceSlotVO;
import com.github.acer20246.resourceflow.vo.SlotVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

/** 时间段服务实现（库存并发扣减由 {@code ResourceSlotMapper#tryOccupy} 在数据库层保证）。 */
@Service
@Slf4j
@RequiredArgsConstructor
public class ResourceSlotServiceImpl implements ResourceSlotService {
    private static final int TASK_BATCH_SIZE = 200;
    private static final int MAX_GENERATE_DAYS = 30;
    private static final int BATCH_INSERT_CHUNK_SIZE = 500;
    /**  当前业务边界为“单时段排他独占”，每个时段只允许 1 笔有效预约。 */
    private static final int SINGLE_BOOKING_CAPACITY = 1;
    private final ResourceSlotMapper resourceSlotMapper;
    private final ResourceMapper resourceMapper;
    private final SlotAutoProperties properties;
    private final ReservationGuard guard;
    /** 分页查询时间段。 */
    @Override
    public PageResult<ResourceSlotVO> getSlots(ResourceSlotPageDTO pageDTO) {
        log.info("获取资源时段: {}", pageDTO);
        long pageNum = pageDTO.getPage() == null || pageDTO.getPage() < 1 ? 1 : pageDTO.getPage();
        long pageSize = pageDTO.getPageSize() == null || pageDTO.getPageSize() < 1 ? 10 : pageDTO.getPageSize();
        Page<ResourceSlot> page = new Page<>(pageNum, pageSize);
        LambdaQueryWrapper<ResourceSlot> wrapper = new LambdaQueryWrapper<>();
        LocalDate date = pageDTO.getSlotDate() != null ? pageDTO.getSlotDate() : LocalDate.now();
        ResourceSlotStatus state = pageDTO.getStatus() == null ? null : pageDTO.getStatus();
        wrapper.eq(pageDTO.getResourceId() != null, ResourceSlot::getResourceId, pageDTO.getResourceId())
                .eq(pageDTO.getSlotDate() != null, ResourceSlot::getSlotDate,date)
                .ge(pageDTO.getStartTime() != null, ResourceSlot::getStartTime, pageDTO.getStartTime())
                .le(pageDTO.getEndTime() != null, ResourceSlot::getEndTime, pageDTO.getEndTime())
                .eq(pageDTO.getStatus() != null, ResourceSlot::getStatus, state)
                .orderByAsc(ResourceSlot::getSlotDate, ResourceSlot::getStartTime, ResourceSlot::getSlotId)
        ;
        Page<ResourceSlot> resultPage = resourceSlotMapper.selectPage(page, wrapper);
        List<ResourceSlotVO> voList = resultPage.getRecords().stream()
                .map(this::toVO)
                .toList();
        return new PageResult<>(voList, page.getCurrent(), page.getSize(),page.getTotal());
    }

    /** 查询指定研修室某一天的全部时间段，按开始时间升序返回。 */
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

    /** 为指定研修室新增时间段（单时段排他独占，bookingCapacity 固定为 1）。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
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
        Resource resource = resourceMapper.lockById(resourceId);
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
        try {
            resourceSlotMapper.insert(slot);
        } catch (DuplicateKeyException e) {
            throw new BusinessException("该研修室当日存在重叠时间段", ErrorCode.RESERVATION_OVERLAP, e);
        }
        return toVO(slot);
    }

    /** 修改时间段状态（使用乐观锁，版本冲突时抛出并发修改异常）。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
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
        if (ResourceSlotStatus.AVAILABLE.equals(targetStatus)) {
            evictSlotFullAfterCommit(slotId);
        }
        return toVO(slot);
    }

    private void evictSlotFullAfterCommit(Long slotId) {
        String fullKey = ReservationKeys.slotFull(slotId);
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(
                    new TransactionSynchronization() {
                        @Override
                        public void afterCommit() {
                            guard.evictSlotFull(fullKey);
                        }
                    });
        } else {
            guard.evictSlotFull(fullKey);
        }
    }
    /** 分批将已结束的 AVAILABLE/FULL 时段状态收敛为 EXPIRED。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public int expireResourceSlots() {
        LocalDateTime now = LocalDateTime.now();
        return resourceSlotMapper.expireResourceSlots(now.toLocalDate(), now.toLocalTime(), TASK_BATCH_SIZE);
    }

    /** 按配置模板为所有已启用研修室幂等补齐默认未来窗口 [today, today + advanceDays] 的时间段。 */
    @Override
    public int generateResourceSlots() {
        LocalDate today = LocalDate.now();
        return generateResourceSlots(today, today.plusDays(Math.max(0, properties.getAdvanceDays())));
    }

    /** 按配置模板为所有已启用研修室幂等补齐指定日期窗口内的时间段。 */
    @Override
    public int generateResourceSlots(LocalDate startDate, LocalDate endDate) {
        LocalDate today = LocalDate.now();
        LocalDate from = startDate == null ? today : startDate;
        LocalDate to = endDate == null ? today.plusDays(Math.max(0, properties.getAdvanceDays())) : endDate;
        if (from.isAfter(to)) {
            throw new BusinessException("开始日期不能晚于结束日期", ErrorCode.BAD_REQUEST);
        }
        long totalDays = ChronoUnit.DAYS.between(from, to) + 1;
        if (totalDays > MAX_GENERATE_DAYS) {
            throw new BusinessException("单次最多批量生成 " + MAX_GENERATE_DAYS + " 天的时段", ErrorCode.BAD_REQUEST);
        }
        List<SlotAutoProperties.TimeSlice> templates = properties.getTemplates();
        if (templates == null || templates.isEmpty()) {
            return 0;
        }
        List<Long> enabledResourceIds = resourceMapper.selectEnabledResourceIds();
        if (enabledResourceIds == null || enabledResourceIds.isEmpty()) {
            return 0;
        }
        List<ResourceSlot> slots = new ArrayList<>();
        for (LocalDate date = from; !date.isAfter(to); date = date.plusDays(1)) {
            for (Long resourceId : enabledResourceIds) {
                for (SlotAutoProperties.TimeSlice slice : templates) {
                    ResourceSlot slot = new ResourceSlot();
                    slot.setResourceId(resourceId);
                    slot.setSlotDate(date);
                    slot.setStartTime(slice.getStart());
                    slot.setEndTime(slice.getEnd());
                    slot.setBookingCapacity(SINGLE_BOOKING_CAPACITY);
                    slot.setStatus(ResourceSlotStatus.AVAILABLE);
                    slots.add(slot);
                }
            }
        }
        if (slots.isEmpty()) {
            return 0;
        }
        int inserted = 0;
        for (int i = 0; i < slots.size(); i += BATCH_INSERT_CHUNK_SIZE) {
            int end = Math.min(i + BATCH_INSERT_CHUNK_SIZE, slots.size());
            inserted += resourceSlotMapper.batchInsert(slots.subList(i, end));
        }
        return inserted;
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
}
