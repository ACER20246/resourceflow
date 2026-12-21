package com.github.acer20246.resourceflow.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.acer20246.resourceflow.common.enums.*;
import com.github.acer20246.resourceflow.common.exception.BusinessException;
import com.github.acer20246.resourceflow.common.redis.ReservationKeys;
import com.github.acer20246.resourceflow.common.result.PageResult;
import com.github.acer20246.resourceflow.dto.WaitlistAdminQueryDTO;
import com.github.acer20246.resourceflow.dto.WaitlistDTO;
import com.github.acer20246.resourceflow.dto.WaitlistPageQueryDTO;
import com.github.acer20246.resourceflow.entity.*;

import com.github.acer20246.resourceflow.mapper.ReservationMapper;
import com.github.acer20246.resourceflow.mapper.ResourceSlotMapper;
import com.github.acer20246.resourceflow.mapper.UserMapper;
import com.github.acer20246.resourceflow.mapper.WaitlistMapper;
import com.github.acer20246.resourceflow.service.OutboxService;
import com.github.acer20246.resourceflow.service.ReservationTxService;
import com.github.acer20246.resourceflow.service.WaitlistService;
import com.github.acer20246.resourceflow.vo.SlotConflictVO;
import com.github.acer20246.resourceflow.vo.WaitListDetailVO;
import com.github.acer20246.resourceflow.vo.WaitlistVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
/**
 * 候补服务实现（状态流转均使用条件更新并清空活跃键；递补依赖调用方持有时段行锁）。
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class WaitlistServiceImpl implements WaitlistService {

    private static final String STATUS_WAITING = "WAITING";
    /** 分页查询每页最大条数限制，防止大页码导致 OOM 或慢查询。 */
    private static final long MAX_PAGE_SIZE = 100;
    private static final int MAX_ACTIVE_WAITLISTS = 3;
    private static final int TASK_BATCH_SIZE = 200;
    private static final int TASK_MAX_BATCHES = 50;
    private final ResourceSlotMapper resourceSlotMapper;
    private final WaitlistMapper waitlistMapper;
    private final ReservationTxService reservationTxService;
    private final UserMapper userMapper;
    private final ReservationMapper reservationMapper;
    private final OutboxService outboxEventService;

    /** 加入候补：同一 requestId 重试返回已有结果；并发重复提交由唯一键兜底。 */
    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public WaitlistVO joinWaitlist(WaitlistDTO item, Long userId) {
        validateJoinRequest(item, userId);

        // 历史结果优先于当前时段状态，已取消、已过期或已递补的请求也能安全重试。
        Waitlist persisted = findByRequestId(userId, item.getRequestId());
        if (persisted != null) {
            return toVOForRequest(persisted, item);
        }
        ResourceSlot slot = resourceSlotMapper.selectByIdForUpdate(item.getSlotId());
        // 等待时段锁期间首个请求可能已经提交。必须先复查历史结果，再判断当前时段状态；
        // 否则后续取消、递补、停用或时间推进会使幂等重试被错误拒绝。
        persisted = findByRequestId(userId, item.getRequestId());
        if (persisted != null) {
            return toVOForRequest(persisted, item);
        }
        reservationTxService.validateWaitlistSlot(slot);
        if (isUserInWaitlist(userId, item.getSlotId())) {
            throw new BusinessException(ErrorCode.WAITLIST_ALREADY_JOINED);
        }
        if (isUserInReservation(userId, item.getSlotId())) {
            throw new BusinessException(ErrorCode.WAITLIST_ALREADY_RESERVED);
        }
        if (hasOverlappingReservation(userId, slot)) {
            throw new BusinessException(ErrorCode.RESERVATION_OVERLAP);
        }
        if (countActiveWaitlists(userId) >= MAX_ACTIVE_WAITLISTS) {
            throw new BusinessException("每人最多同时候补 " + MAX_ACTIVE_WAITLISTS + " 个时段", ErrorCode.BAD_REQUEST);
        }

        Waitlist newWaitlist = new Waitlist();
        BeanUtils.copyProperties(item, newWaitlist);
        newWaitlist.setUserId(userId);
        newWaitlist.setResourceId(slot.getResourceId());
        newWaitlist.setCreatedAt(LocalDateTime.now());
        newWaitlist.setUpdatedAt(LocalDateTime.now());
        newWaitlist.setStatus(WaitlistStatus.WAITING);
        newWaitlist.setActiveKey(userId + ":" + item.getSlotId());
        newWaitlist.setQueueNo(waitlistMapper.selectMaxQueueNo(slot.getSlotId()));
        try {
            if (waitlistMapper.insert(newWaitlist) == 0) {
                throw new IllegalStateException("加入候补失败");
            }
        } catch (DuplicateKeyException e) {
            Waitlist existing = findByRequestId(userId, item.getRequestId());
            if (existing != null) {
                return toVOForRequest(existing, item);
            }
            if (isUserInWaitlist(userId, item.getSlotId())) {
                throw new BusinessException(ErrorCode.WAITLIST_ALREADY_JOINED);
            }
            throw e;
        }
        return convertToWaitlistVO(newWaitlist);
    }

    private void validateJoinRequest(WaitlistDTO item, Long userId) {
        if (userId == null || item == null || item.getSlotId() == null
                || item.getRequestId() == null || item.getRequestId().isBlank()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST);
        }
        try {
            ReservationKeys.validateRequestId(item.getRequestId());
        } catch (IllegalArgumentException e) {
            throw new BusinessException(e.getMessage(), ErrorCode.BAD_REQUEST, e);
        }
    }

    private Waitlist findByRequestId(Long userId, String requestId) {
        return waitlistMapper.selectOne(new LambdaQueryWrapper<Waitlist>()
                .eq(Waitlist::getUserId, userId)
                .eq(Waitlist::getRequestId, requestId)
                .last("LIMIT 1"));
    }

    private WaitlistVO toVOForRequest(Waitlist waitlist, WaitlistDTO item) {
        if (!Objects.equals(waitlist.getSlotId(), item.getSlotId())) {
            throw new BusinessException(ErrorCode.WAITLIST_REQUEST_CONFLICT);
        }
        return convertToWaitlistVO(waitlist);
    }

    @Override
    public PageResult<WaitListDetailVO> getMyWaitlists(WaitlistPageQueryDTO query, Long userId) {
        if (userId == null) {
            throw new BusinessException("用户ID不能为空", ErrorCode.BAD_REQUEST);
        }
        WaitlistPageQueryDTO safeQuery = query == null ? new WaitlistPageQueryDTO() : query;
        long pageNum = safeQuery.getPage() == null || safeQuery.getPage() < 1 ? 1 : safeQuery.getPage();
        long rawPageSize = safeQuery.getPageSize() == null || safeQuery.getPageSize() < 1 ? 10 : safeQuery.getPageSize();
        long pageSize = Math.min(rawPageSize, MAX_PAGE_SIZE);
        Page<WaitListDetailVO> page = new Page<>(pageNum, pageSize);
        LocalDate startDate = safeQuery.getStartDate();
        LocalDate endDate = safeQuery.getEndDate();
        if (startDate != null && endDate != null && startDate.isAfter(endDate)) {
            throw new BusinessException("开始日期不能晚于结束日期", ErrorCode.BAD_REQUEST);
        }
        LocalDateTime from = startDate == null ? null : startDate.atStartOfDay();
        LocalDateTime to = endDate == null ? null : endDate.plusDays(1).atStartOfDay();
        String resourceName = escapeLikeKeyword(safeQuery.getResourceName());
        IPage<WaitListDetailVO> resultPage = waitlistMapper.getWaitList(
                page, userId, safeQuery.getStatus(), resourceName, null, from, to);
        List<WaitListDetailVO> records = resultPage.getRecords() == null ? List.of() : resultPage.getRecords();
        return new PageResult<>(records, resultPage.getCurrent(), resultPage.getSize(), resultPage.getTotal());
    }

    @Override
    public PageResult<WaitListDetailVO> getWaitlistsForAdmin(WaitlistAdminQueryDTO queryDTO) {
        WaitlistAdminQueryDTO safeQuery = queryDTO != null ? queryDTO : new WaitlistAdminQueryDTO();
        long pageNum = safeQuery.getPage() == null || safeQuery.getPage() < 1 ? 1 : safeQuery.getPage();
        long rawPageSize = safeQuery.getPageSize() == null || safeQuery.getPageSize() < 1 ? 10 : safeQuery.getPageSize();
        long pageSize = Math.min(rawPageSize, MAX_PAGE_SIZE);
        Page<WaitListDetailVO> page = new Page<>(pageNum, pageSize);
        LocalDate startDate = safeQuery.getStartDate();
        LocalDate endDate = safeQuery.getEndDate();
        if (startDate != null && endDate != null && startDate.isAfter(endDate)) {
            throw new BusinessException("开始日期不能晚于结束日期", ErrorCode.BAD_REQUEST);
        }
        LocalDateTime from = startDate == null ? null : startDate.atStartOfDay();
        LocalDateTime to = endDate == null ? null : endDate.plusDays(1).atStartOfDay();
        String studentNumber = trimToNull(safeQuery.getStudentNumber());
        String resourceName = escapeLikeKeyword(safeQuery.getResourceName());

        IPage<WaitListDetailVO> resultPage = waitlistMapper.getWaitList(
                page, null, safeQuery.getStatus(), resourceName, studentNumber, from, to);
        List<WaitListDetailVO> records = resultPage.getRecords() == null ? List.of() : resultPage.getRecords();
        return new PageResult<>(records, resultPage.getCurrent(), resultPage.getSize(), resultPage.getTotal());
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static String escapeLikeKeyword(String keyword) {
        String trimmed = trimToNull(keyword);
        if (trimmed == null) {
            return null;
        }
        return trimmed.replace("!", "!!")
                .replace("%", "!%")
                .replace("_", "!_");
    }

    @Override
    public WaitListDetailVO getWaitlistDetails(Long waitlistId, Long userId) {
        if(userId == null) {
            throw new BusinessException("用户ID不能为空", ErrorCode.BAD_REQUEST);
        }
        if(waitlistId == null) {
            throw new BusinessException("候补记录ID不能为空", ErrorCode.BAD_REQUEST);
        }
        Waitlist waitlist = waitlistMapper.selectById(waitlistId);
        if (waitlist == null || !Objects.equals(waitlist.getUserId(), userId)) {
            throw new BusinessException(ErrorCode.WAITLIST_NOT_FOUND);
        }
        WaitListDetailVO detail = waitlistMapper.getWaitlistDetails(waitlistId);
        if (detail == null) {
            throw new BusinessException(ErrorCode.WAITLIST_NOT_FOUND);
        }
        return detail;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void cancelWaitlist(Long waitlistId, Long userId) {
        Waitlist waitlist = waitlistMapper.selectById(waitlistId);
        if (waitlist == null || !Objects.equals(waitlist.getUserId(), userId)) {
            throw new BusinessException(ErrorCode.WAITLIST_NOT_FOUND);
        }
        cancelWaiting(waitlist, userId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void cancelWaitlistForAdmin(Long waitlistId) {
        Waitlist waitlist = waitlistMapper.selectById(waitlistId);
        if (waitlist == null) {
            throw new BusinessException(ErrorCode.WAITLIST_NOT_FOUND);
        }
        // 管理端由 /api/admin/** 统一鉴权；普通用户路径仍强制携带本人 userId。
        cancelWaiting(waitlist, null);
    }

    private void cancelWaiting(Waitlist waitlist, Long ownerId) {
        if (!WaitlistStatus.WAITING.equals(waitlist.getStatus())) {
            throw new BusinessException(ErrorCode.WAITLIST_STATUS_INVALID);
        }
        // 状态放进 WHERE，SQL 同时清空 active_key；ownerId 为空只用于已鉴权的管理端入口。
        if (waitlistMapper.cancelWaiting(waitlist.getWaitlistId(), ownerId, LocalDateTime.now()) == 0) {
            throw new BusinessException(ErrorCode.WAITLIST_STATUS_INVALID);
        }
    }
    /**
     * 将候补实体转换为轻量候补视图。
     *
     * @param waitlist 候补实体
     * @return 包含候补 ID、时段 ID、状态和队列序号的视图
     */
    public WaitlistVO convertToWaitlistVO(Waitlist waitlist) {
        return WaitlistVO.builder()
                .waitlistId(waitlist.getWaitlistId())
                .slotId(waitlist.getSlotId())
                .status(waitlist.getStatus())
                .queueNo(waitlist.getQueueNo())
                .build();
    }

    /** 递补队首候补（依赖调用方持有时段行锁；用户失效/冲突标记跳过，系统异常抛出回滚）。 */
    @Override
    @Transactional(rollbackFor = Exception.class, noRollbackFor = BusinessException.class, isolation = Isolation.READ_COMMITTED)
    public Boolean promoteNext(Long slotId) {
        if (slotId == null) {
            throw new IllegalArgumentException("时间段不为空");
        }
        ResourceSlot slot = resourceSlotMapper.selectByIdForUpdate(slotId);
        LocalDateTime now = LocalDateTime.now();
        if (slot == null || slot.getSlotDate() == null || slot.getStartTime() == null || slot.getEndTime() == null || !slot.getSlotDate().atTime(slot.getStartTime()).isAfter(now)) {
            return false;
        }
        while (true) {
            Waitlist nextWaitlist = waitlistMapper.selectFirstWaitingBySlotId(slotId);
            if (nextWaitlist == null) {
                return false; // 没有等待用户
            }
            User user = userMapper.selectById(nextWaitlist.getUserId());
            if (user == null || Status.DISABLED == user.getStatus()) {
                waitlistMapper.markSkipped(nextWaitlist.getWaitlistId(), "EXPIRED", now);
                continue;
            }
            if (isUserInReservation(nextWaitlist.getUserId(), slotId)
                    || hasOverlappingReservation(nextWaitlist.getUserId(), slot)) {
                waitlistMapper.markSkipped(nextWaitlist.getWaitlistId(), "EXPIRED", now);
                continue;
            }
            try {
                Reservation reservation = reservationTxService.createFromWaitlist(nextWaitlist);
                if (reservation == null) {
                    throw new BusinessException(ErrorCode.RESERVATION_CREATE_FAILED);
                }
                // 条件更新并原子清空 active_key；该行已被 FOR UPDATE 锁住，更新失败说明数据不一致
                if (waitlistMapper.markPromoted(nextWaitlist.getWaitlistId(), LocalDateTime.now()) == 0) {
                    throw new IllegalStateException("候补状态更新失败");
                }
                promoteOutboxEvent(nextWaitlist.getWaitlistId(), nextWaitlist.getUserId(), reservation.getReservationId(),
                        slot.getResourceId(), slot.getSlotId(), slot.getSlotDate(), slot.getStartTime(), slot.getEndTime());
                return true;
            } catch (BusinessException e) {
                if (!isUserLevelFailure(e.getCode())) {
                    log.info("时段或资源暂不可递补，保留候补队列等待后续处理: slotId={}, reason={}",
                            slotId, e.getMessage());
                    return false;
                }
                // 仅用户自身失效（禁用/不存在/时间重叠）才跳过该候补，避免资源或时段异常时误杀整队。
                log.info("候补用户无效，跳过并继续处理: waitlistId={}, reason={}",
                        nextWaitlist.getWaitlistId(), e.getMessage());
                if (waitlistMapper.markSkipped(nextWaitlist.getWaitlistId(), "EXPIRED", LocalDateTime.now()) == 0) {
                    throw new BusinessException("更新候补状态失败");
                }
            } catch (RuntimeException e) {
                // 数据库等系统异常必须抛出，让事务回滚并由上层重试。
                log.error("提升候补时发生系统异常，保留候补以便重试: waitlistId={}",
                        nextWaitlist.getWaitlistId(), e);
                throw e;
            }
        }
    }

    /** 检查用户是否已在该时段拥有 CONFIRMED 预约。 */
    private boolean isUserInReservation(Long userId, Long slotId) {
        return reservationMapper.selectCount(new LambdaQueryWrapper<Reservation>()
                .eq(Reservation::getUserId, userId)
                .eq(Reservation::getStatus, ReservationStatus.CONFIRMED.name())
                .eq(Reservation::getSlotId, slotId)) > 0;
    }

    /** 检查用户是否有与给定资源时段重叠的预约。 */
    private boolean hasOverlappingReservation(Long userId, ResourceSlot slot) {
        SlotConflictVO conflict = reservationMapper.selectUserOverlaps(
                userId,
                slot.getSlotDate(),
                slot.getStartTime(),
                slot.getEndTime(),
                null,
                ReservationStatus.occupyingNames());

        return conflict != null;
    }

    /**
     * 检查用户是否已在指定时段处于等待中的候补状态。
     *
     * @param userId 用户 ID
     * @param slotId 时段 ID
     * @return 存在 {@code WAITING} 状态候补时返回 {@code true}，否则返回 {@code false}
     */
    public boolean isUserInWaitlist(Long userId, Long slotId) {
        LambdaQueryWrapper<Waitlist> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Waitlist::getUserId, userId)
                .eq(Waitlist::getSlotId, slotId)
                .eq(Waitlist::getStatus, STATUS_WAITING);
        return waitlistMapper.selectCount(wrapper) > 0;
    }

    /** 统计用户当前处于等待中的候补数量。 */
    private long countActiveWaitlists(Long userId) {
        Long count = waitlistMapper.selectCount(new LambdaQueryWrapper<Waitlist>()
                .eq(Waitlist::getUserId, userId)
                .eq(Waitlist::getStatus, STATUS_WAITING));
        return count == null ? 0L : count;
    }

    private boolean isUserLevelFailure(ErrorCode code) {
        return code == ErrorCode.USER_NOT_FOUND || code == ErrorCode.AUTH_USER_DISABLED || code == ErrorCode.RESERVATION_OVERLAP;
    }

    /** 分批清理已到开始时间的 WAITING 候补并清空活跃键。 */
    @Override
    public int expireWaitlists() {
        LocalDateTime now = LocalDateTime.now();
        LocalDate today = now.toLocalDate();
        LocalTime nowTime = now.toLocalTime();
        int total = 0;
        for (int batchIndex = 0; batchIndex < TASK_MAX_BATCHES; batchIndex++) {
            List<Long> ids = waitlistMapper.selectExpiredWaitingIds(today, nowTime, TASK_BATCH_SIZE);
            if (ids == null || ids.isEmpty()) {
                break;
            }
            total += waitlistMapper.expireByIds(ids, now);
            if (ids.size() < TASK_BATCH_SIZE) {
                break;
            }
        }
        log.info("过期候补清理完成: {} 条", total);
        return total;
    }
    /**
     * 发送候补事件到消息队列。
     */
    public void promoteOutboxEvent(Long waitlistId , Long userId, Long reservationId, Long resourceId,Long slotId,  LocalDate slotDate, LocalTime startTime, LocalTime endTime) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("userId", userId);
        payload.put("reservationId", reservationId);
        payload.put("waitlistId", waitlistId);
        payload.put("slotId", slotId);
        payload.put("resourceId", resourceId);       // 时段快照
        payload.put("slotDate", slotDate.toString());
        // 递补时段 ID
        payload.put("startTime", startTime.toString());
        payload.put("endTime", endTime.toString());
        outboxEventService.publish(
                "WAITLIST_PROMOTED:" + waitlistId,
                "WAITLIST_PROMOTED",
                payload
        );
    }
}
