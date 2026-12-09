package com.github.acer20246.resourceflow.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.acer20246.resourceflow.common.enums.ErrorCode;
import com.github.acer20246.resourceflow.common.enums.ReservationStatus;
import com.github.acer20246.resourceflow.common.enums.Status;
import com.github.acer20246.resourceflow.common.enums.WaitlistStatus;
import com.github.acer20246.resourceflow.common.exception.BusinessException;
import com.github.acer20246.resourceflow.common.redis.ReservationKeys;
import com.github.acer20246.resourceflow.common.result.PageResult;
import com.github.acer20246.resourceflow.dto.WaitlistAdminQueryDTO;
import com.github.acer20246.resourceflow.dto.WaitlistDTO;
import com.github.acer20246.resourceflow.dto.WaitlistPageQueryDTO;
import com.github.acer20246.resourceflow.entity.Reservation;
import com.github.acer20246.resourceflow.entity.ResourceSlot;
import com.github.acer20246.resourceflow.entity.User;
import com.github.acer20246.resourceflow.entity.Waitlist;

import com.github.acer20246.resourceflow.mapper.ReservationMapper;
import com.github.acer20246.resourceflow.mapper.ResourceSlotMapper;
import com.github.acer20246.resourceflow.mapper.UserMapper;
import com.github.acer20246.resourceflow.mapper.WaitlistMapper;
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
import java.util.List;
import java.util.Objects;


/**
 * 候补服务实现。
 *
 * <p>加入候补在时段行锁内先复查幂等记录再校验时段状态，保证已取消、已递补等历史请求可以安全重试。
 * 取消和过期均使用条件更新并清空活跃键，防止同一用户同一时段产生多条有效候补。
 * 递补依赖调用方已持有时间段行锁，按队首顺序跳过无效用户。</p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class WaitlistServiceImpl implements WaitlistService {

    private static final String STATUS_WAITING = "WAITING";
    /** 分页查询每页最大条数限制，防止大页码导致 OOM 或慢查询。 */
    private static final long MAX_PAGE_SIZE = 100;
    private static final int TASK_BATCH_SIZE = 200;
    private final ResourceSlotMapper resourceSlotMapper;
    private final WaitlistMapper waitlistMapper;;
    private final ReservationTxService reservationTxService;
    private final UserMapper userMapper;
    private final ReservationMapper reservationMapper;

    /**
     * 加入候补：先在时段行锁内复查幂等记录，再校验时段已满且可候补，最后去重并排队。
     *
     * <p>同一 requestId 重试返回已有结果；并发重复提交由唯一键兜底并回读已存在记录。</p>
     *
     * @param item   候补请求
     * @param userId 当前用户 ID
     * @return 加入后的候补记录
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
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
                // 锁读既能串行化同一幂等号，也能在唯一键冲突后读到另一事务的最新提交。
                .last("LIMIT 1 FOR UPDATE"));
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
     * 将 Waitlist 实体转换为轻量候补视图。
     *
     * @param waitlist 候补实体
     * @return 候补视图
     */
    public WaitlistVO convertToWaitlistVO(Waitlist waitlist) {
        return WaitlistVO.builder()
                .waitlistId(waitlist.getWaitlistId())
                .slotId(waitlist.getSlotId())
                .status(waitlist.getStatus())
                .queueNo(waitlist.getQueueNo())
                .build();
    }

    /**
     * 递补该时段队首候补：跳过已停用或存在预约冲突的用户，成功创建预约后将候补标记为已递补。
     *
     * <p>依赖调用方已持有时间段行锁；业务失败（用户失效、冲突等）标记跳过后继续处理下一位，
     * 数据库等系统异常则抛出以触发回滚和重试。</p>
     *
     * @param slotId 时间段 ID
     * @return true 表示成功递补一人，false 表示没有可递补的候补或时段已不可用
     */
    @Override
    @Transactional(rollbackFor = Exception.class, noRollbackFor = BusinessException.class,
            isolation = Isolation.READ_COMMITTED)
    public Boolean promoteNext(Long slotId) {
        if (slotId == null) {
            throw new IllegalArgumentException("时间段不为空");
        }
        ResourceSlot slot = resourceSlotMapper.selectByIdForUpdate(slotId);
        LocalDateTime now = LocalDateTime.now();
        if (slot == null
                || slot.getSlotDate() == null
                || slot.getStartTime() == null
                || slot.getEndTime() == null
                || !slot.getSlotDate().atTime(slot.getStartTime()).isAfter(now)) {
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
                return true;
            } catch (BusinessException e) {
                // 候补用户已失效、冲突或重复预约等业务失败不应阻断后续候补。
                log.info("候补无效，跳过并继续处理: waitlistId={}, reason={}",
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

    /**
     * 检查用户是否已在该时段拥有 CONFIRMED 预约。
     *
     * @param userId 用户 ID
     * @param slotId 时间段 ID
     * @return true 表示已存在有效预约
     */
    private boolean isUserInReservation(Long userId, Long slotId) {
        return reservationMapper.selectCount(new LambdaQueryWrapper<Reservation>()
                .eq(Reservation::getUserId, userId)
                .eq(Reservation::getStatus, ReservationStatus.CONFIRMED.name())
                .eq(Reservation::getSlotId, slotId)) > 0;
    }

    /**
     * 检查用户是否有与给定资源时段重叠的预约
     * @param userId 用户 ID
     * @param slot 资源时段
     * @return true 如果有重叠的预约，false 否则
     */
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
     * 检查用户是否已在该时段处于 WAITING 候补中。
     *
     * @param userId 用户 ID
     * @param slotId 时间段 ID
     * @return true 表示已在候补队列中
     */
    public boolean isUserInWaitlist(Long userId, Long slotId) {
        LambdaQueryWrapper<Waitlist> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Waitlist::getUserId, userId)
                .eq(Waitlist::getSlotId, slotId)
                .eq(Waitlist::getStatus, STATUS_WAITING);
        return waitlistMapper.selectCount(wrapper) > 0;
    }

    /**
     * 过期候补记录：按关联时段的开始时间（已开场或已过期）批量更新，并显式清空活跃键，
     * 避免过期记录继续占用唯一键导致用户无法重新排队。
     *
     * @return 过期的候补数量
     */
    @Override
    public int expireWaitlists() {
        LocalDateTime now = LocalDateTime.now();
        int expired = waitlistMapper.expireWaitingBefore(now.toLocalDate(), now.toLocalTime(), now);
        log.info("过期候补清理完成: {} 条", expired);
        return expired;
    }
}
