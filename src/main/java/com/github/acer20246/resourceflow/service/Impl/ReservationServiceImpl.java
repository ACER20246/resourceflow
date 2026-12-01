package com.github.acer20246.resourceflow.service.Impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.acer20246.resourceflow.common.enums.ErrorCode;
import com.github.acer20246.resourceflow.common.enums.ReservationStatus;
import com.github.acer20246.resourceflow.common.exception.BusinessException;
import com.github.acer20246.resourceflow.common.redis.ReservationKeys;
import com.github.acer20246.resourceflow.common.result.PageResult;
import com.github.acer20246.resourceflow.dto.ReservationAdminQueryDTO;
import com.github.acer20246.resourceflow.dto.ReservationDTO;
import com.github.acer20246.resourceflow.dto.ReservationPageQueryDTO;
import com.github.acer20246.resourceflow.entity.Reservation;
import com.github.acer20246.resourceflow.entity.ResourceSlot;
import com.github.acer20246.resourceflow.mapper.ReservationMapper;
import com.github.acer20246.resourceflow.mapper.ResourceSlotMapper;
import com.github.acer20246.resourceflow.service.ReservationGuard;
import com.github.acer20246.resourceflow.service.ReservationService;
import com.github.acer20246.resourceflow.service.ReservationTxService;
import com.github.acer20246.resourceflow.service.WaitlistService;
import com.github.acer20246.resourceflow.vo.ReservationVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

import static com.github.acer20246.resourceflow.common.enums.ErrorCode.RESERVATION_FORBIDDEN;

/**
 * 预约服务实现。
 *
 * <p>创建预约按「锁定时段行 → 锁定用户行 → 幂等校验 → 时段校验 → 时间重叠校验 → 原子扣减名额 → 落库」
 * 的顺序执行，所有创建入口（直接预约、候补递补）统一按先时段、后用户的顺序加锁；
 * 库存扣减依赖数据库条件更新保证不超卖；状态变更统一走
 * {@code ReservationStatus} 状态机，取消与失效会回补名额。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ReservationServiceImpl implements ReservationService {

    /** 定时任务单批处理上限，避免长事务。 */
    private static final int TASK_BATCH_SIZE = 200;
    /** 分页查询每页最大条数限制，防止大页码导致 OOM 或慢查询。 */
    private static final long MAX_PAGE_SIZE = 100;
    @Value("${resourceflow.reservation.check-in-grace-minutes:15}")
    private long checkInGraceMinutes;

    private final ReservationMapper reservationMapper;
    private final ResourceSlotMapper resourceSlotMapper;
    private final ReservationTxService reservationTxService;
    private final ReservationGuard guard;
    private final WaitlistService waitlistService;
    private final TransactionTemplate transactionTemplate;

    /** PENDING 状态超时时间（分钟），超过后自动失效并回补名额。 */
    @Value("${resourceflow.reservation.pending-timeout-minutes:15}")
    private long pendingTimeoutMinutes;

    @Override
    public ReservationVO getReservationById(Long reservationId, Long operatorId, boolean admin) {
        Reservation reservation = requireReservation(reservationId);
        if (!admin && !Objects.equals(reservation.getUserId(), operatorId)) {
            throw new BusinessException(ErrorCode.RESERVATION_FORBIDDEN);
        }
        return reservationTxService.toVO(reservation);
    }

    @Override
    // 注意：这里不能开事务。真正的写事务在 reservationTxService.create() 里，
    // 由它以「先锁 S 再锁 U」的顺序开启；若外层先开事务，loadBookableSlot 的普通读
    // 会提前固定 RR 快照，使 U 锁后的重叠校验读到旧数据。
    public ReservationVO createReservation(Long userId, ReservationDTO dto) {
        validateCreateRequest(userId, dto);

        // 持久化幂等优先于时段状态校验：首次请求成功后，即使时段开始或停用，重试仍能取回原结果。
        Reservation persisted = reservationTxService.findByRequestId(userId, dto.getRequestId());
        if (persisted != null) {
            return reservationTxService.toVOForRequest(persisted, dto.getResourceId(), dto.getSlotId());
        }

        // 只有新请求才校验当前可约状态并构建 Redis 占位参数。
        ResourceSlot slot = reservationTxService.loadBookableSlot(dto.getResourceId(), dto.getSlotId());
        String slotKey = ReservationKeys.slot(slot);
        String idemKey = ReservationKeys.idempotent(userId, dto.getRequestId());
        String token = ReservationGuard.token(userId, dto.getRequestId());

        if(slot.getReservedCount()>=slot.getBookingCapacity() || "FULL".equals(slot.getStatus())) {
            throw new BusinessException(ErrorCode.RESERVATION_SLOT_FULL);
        }

        ReservationGuard.IdemOutcome idemOutcome = guard.tryAcquire(idemKey, token);
        switch (idemOutcome.state()) {
            case DONE -> {
                log.info("幂等键已完成，直接返回结果: userId={}, requestId={}", userId, dto.getRequestId());
                return reservationTxService.toVOForRequest(
                        requireReservation(idemOutcome.reservationId()), dto.getResourceId(), dto.getSlotId());
            }
            case IN_PROGRESS -> {
                log.warn("幂等键正在处理中，请勿重复提交: userId={}, requestId={}", userId, dto.getRequestId());
                throw new BusinessException("请求正在处理中，请勿重复提交");
            }
            case DEGRADED -> log.warn("幂等键获取失败，降级处理: userId={}, requestId={}", userId, dto.getRequestId());
            case ACQUIRED -> log.info("幂等键获取成功，继续处理: userId={}, requestId={}", userId, dto.getRequestId());
        }

        ReservationGuard.OccupyResult occupyResult = guard.tryOccupy(slotKey, slot.getBookingCapacity(), token);
        if (occupyResult == ReservationGuard.OccupyResult.FULL) {
            guard.clear(idemKey, token);
            throw new BusinessException(ErrorCode.RESERVATION_SLOT_FULL);
        }
        if (occupyResult == ReservationGuard.OccupyResult.ALREADY_OCCUPIED) {
            Reservation existing = reservationTxService.findByRequestId(userId, dto.getRequestId());
            if (existing != null) {
                ReservationVO result = reservationTxService.toVOForRequest(
                        existing, dto.getResourceId(), dto.getSlotId());
                guard.markDone(idemKey, existing.getReservationId());
                return result;
            }
        }
        try {
            ReservationVO vo = reservationTxService.create(userId, dto);
            guard.markDone(idemKey, vo.getReservationId());
            return vo;
        } catch (RuntimeException e) {
            log.error("创建预约失败", e);
            guard.release(slotKey, token);
            guard.clear(idemKey, token);
            throw e;
        }
    }

    @Override
    public PageResult<ReservationVO> getMyReservations(Long userId, ReservationPageQueryDTO queryDTO) {
        if (userId == null) {
            throw new BusinessException("用户ID不能为空", ErrorCode.BAD_REQUEST);
        }
        ReservationPageQueryDTO safeQuery = queryDTO != null ? queryDTO : new ReservationPageQueryDTO();
        long pageNum = safeQuery.getPage() == null || safeQuery.getPage() < 1 ? 1 : safeQuery.getPage();
        long rawPageSize = safeQuery.getPageSize() == null || safeQuery.getPageSize() < 1 ? 10 : safeQuery.getPageSize();
        long pageSize = Math.min(rawPageSize, MAX_PAGE_SIZE);
        Page<ReservationVO> page = new Page<>(pageNum, pageSize);

        LocalDate startDate = safeQuery.getStartDate();
        LocalDate endDate = safeQuery.getEndDate();
        if (startDate != null && endDate != null && startDate.isAfter(endDate)) {
            throw new BusinessException("开始日期不能晚于结束日期", ErrorCode.BAD_REQUEST);
        }
        LocalDateTime from = startDate == null ? null : startDate.atStartOfDay();
        LocalDateTime to = endDate == null ? null : endDate.plusDays(1).atStartOfDay();
        String resourceName = escapeLikeKeyword(safeQuery.getResourceName());

        IPage<ReservationVO> resultPage = reservationMapper.getReservation(
                page, userId, safeQuery.getStatus(), resourceName, null, from, to);
        List<ReservationVO> records = resultPage.getRecords() == null ? List.of() : resultPage.getRecords();
        LocalDateTime now = LocalDateTime.now();
        records.forEach(vo -> reservationTxService.fillCheckInFields(vo, now));
        return new PageResult<>(records, resultPage.getCurrent(), resultPage.getSize(), resultPage.getTotal());
    }

    @Override
    public PageResult<ReservationVO> getReservationsForAdmin(ReservationAdminQueryDTO queryDTO) {
        ReservationAdminQueryDTO safeQuery = queryDTO != null ? queryDTO : new ReservationAdminQueryDTO();
        long pageNum = safeQuery.getPage() == null || safeQuery.getPage() < 1 ? 1 : safeQuery.getPage();
        long rawPageSize = safeQuery.getPageSize() == null || safeQuery.getPageSize() < 1 ? 10 : safeQuery.getPageSize();
        long pageSize = Math.min(rawPageSize, MAX_PAGE_SIZE);
        Page<ReservationVO> page = new Page<>(pageNum, pageSize);

        LocalDate startDate = safeQuery.getStartDate();
        LocalDate endDate = safeQuery.getEndDate();
        if (startDate != null && endDate != null && startDate.isAfter(endDate)) {
            throw new BusinessException("开始日期不能晚于结束日期", ErrorCode.BAD_REQUEST);
        }
        LocalDateTime from = startDate == null ? null : startDate.atStartOfDay();
        LocalDateTime to = endDate == null ? null : endDate.plusDays(1).atStartOfDay();
        String studentNumber = trimToNull(safeQuery.getStudentNumber());

        IPage<ReservationVO> resultPage = reservationMapper.getReservation(
                page, null, safeQuery.getStatus(), null, studentNumber, from, to);
        List<ReservationVO> records = resultPage.getRecords() == null ? List.of() : resultPage.getRecords();
        LocalDateTime now = LocalDateTime.now();
        records.forEach(vo -> reservationTxService.fillCheckInFields(vo, now));
        return new PageResult<>(records, resultPage.getCurrent(), resultPage.getSize(), resultPage.getTotal());
    }

    /**
     *
     * @param keyword
     * @return
     */
    private static String escapeLikeKeyword(String keyword) {
        if (keyword == null) {
            return null;
        }
        String trimmed = keyword.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        return trimmed.replace("!", "!!")
                .replace("%", "!%")
                .replace("_", "!_");
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public ReservationVO cancelReservation(Long reservationId, Long operatorId, boolean admin) {
        Reservation reservation = requireReservation(reservationId);
        checkOwnership(reservation, operatorId, admin);
        doCancel(reservation);
        return reservationTxService.toVO(requireReservation(reservationId));
    }

    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public ReservationVO changeStatus(Long reservationId, ReservationStatus targetStatus, Long operatorId, boolean admin) {
        if (targetStatus == null) {
            throw new BusinessException("预约状态不能为空", ErrorCode.BAD_REQUEST);
        }
        Reservation reservation = requireReservation(reservationId);
        checkOwnership(reservation, operatorId, admin);
        ReservationStatus current = reservation.getStatus();
        if (!current.canTransitTo(targetStatus)) {
            throw new BusinessException(
                    "预约状态不允许从 %s 流转到 %s".formatted(current.name(), targetStatus.name()),
                    ErrorCode.RESERVATION_STATUS_INVALID);
        }
        switch (targetStatus) {
            case CANCELLED -> doCancel(reservation);
            case COMPLETED -> doComplete(reservation, admin);
            case EXPIRED -> applyTransition(reservation, ReservationStatus.EXPIRED);
            default -> throw new BusinessException(ErrorCode.RESERVATION_STATUS_INVALID);
        }
        return reservationTxService.toVO(requireReservation(reservationId));
    }

    @Override
    public int completeFinishedReservations() {
        LocalDateTime now = LocalDateTime.now();
        List<Reservation> finished = reservationMapper.selectFinishedConfirmed(now, TASK_BATCH_SIZE);
        int affected = 0;
        for (Reservation reservation : finished) {
            try {
                Boolean handled = transactionTemplate.execute(status -> transit(reservation, ReservationStatus.COMPLETED));
                if (Boolean.TRUE.equals(handled)) {
                    affected++;
                }
            } catch (RuntimeException e) {
                log.error("定时完成预约失败，跳过该记录: reservationId={}", reservation.getReservationId(), e);
            }
        }
        return affected;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean checkInReservation(Long reservationId, Long operatorId,boolean admin) {
        Reservation reservation = requireReservation(reservationId);
        log.info("预约签到: reservationId={}, userId={}", reservationId, operatorId);
        if (!Objects.equals(reservation.getStatus(), ReservationStatus.CONFIRMED.name())) {
            throw new BusinessException(ErrorCode.RESERVATION_STATUS_INVALID);
        }
        if(!Objects.equals(reservation.getUserId(),operatorId)&&!admin) {
            log.error("无权操作他人的预约");
            throw new BusinessException(ErrorCode.RESERVATION_FORBIDDEN);
        }
        if(reservation.getCheckedInAt() != null) {
            throw new BusinessException(ErrorCode.RESERVATION_STATUS_INVALID);
        }
        ResourceSlot slot = resourceSlotMapper.selectById(reservation.getSlotId());
        if(slot == null) {
            throw new BusinessException("预约对应的时间段不存在");
        }
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime slotStart = slot.getSlotDate().atTime(slot.getStartTime());
        if(now.isBefore(slotStart)) {
            throw new BusinessException("预约尚未开始，无法签到");
        }
        if(now.isAfter(slotStart.plusMinutes(checkInGraceMinutes))) {
            throw new BusinessException("签到已过宽限期，无法签到");
        }
        if(reservationMapper.checkInReservation(reservationId) == 0) {
            throw new BusinessException("预约状态已被并发修改，请刷新后重试");
        }
        log.info("预约签到成功: reservationId={}, userId={}", reservationId, operatorId);
        return true;
    }
    /**
     * 检查操作权限：普通用户只能操作自己的预约，管理员可以操作所有预约。
     */
    public void checkOwnership(Reservation reservation, Long operatorId, boolean admin) {
        if (!admin && !Objects.equals(reservation.getUserId(), operatorId)) {
            log.error("无权操作他人的预约");
            throw new BusinessException(ErrorCode.RESERVATION_FORBIDDEN);
        }
    }

    /**
     * 取消预约前置校验与状态流转：仅允许未签到且未开始的 CONFIRMED 预约取消。
     */
     public void doCancel(Reservation reservation) {
        ReservationStatus current = reservation.getStatus();
        if (!current.canTransitTo(ReservationStatus.CANCELLED)) {
            throw new BusinessException(
                    "预约状态不允许从 %s 流转到 %s".formatted(current.name(), ReservationStatus.CANCELLED.name()),
                    ErrorCode.RESERVATION_STATUS_INVALID);
        }
        if (reservation.getCheckedInAt() != null) {
            throw new BusinessException("预约已签到，无法取消", ErrorCode.RESERVATION_STATUS_INVALID);
        }
        ResourceSlot slot = resourceSlotMapper.selectById(reservation.getSlotId());
        if (slot == null) {
            throw new BusinessException(ErrorCode.RESOURCE_SLOT_NOT_FOUND);
        }
        LocalDateTime slotStart = slot.getSlotDate().atTime(slot.getStartTime());
        if (!LocalDateTime.now().isBefore(slotStart)) {
            throw new BusinessException("预约已开始，无法取消", ErrorCode.RESERVATION_STATUS_INVALID);
        }
        applyTransition(reservation, ReservationStatus.CANCELLED);
    }

    /**
     * 完成预约前置校验与状态流转：普通用户需已签到，且当前时间在时段范围内。
     */
    public void doComplete(Reservation reservation, boolean admin) {
        if (!ReservationStatus.CONFIRMED.name().equals(reservation.getStatus())) {
            throw new BusinessException(ErrorCode.RESERVATION_STATUS_INVALID);
        }
        if (!admin && reservation.getCheckedInAt() == null) {
            throw new BusinessException(ErrorCode.RESERVATION_STATUS_INVALID);
        }
        ResourceSlot slot = resourceSlotMapper.selectById(reservation.getSlotId());
        if (slot == null) {
            throw new BusinessException(ErrorCode.RESOURCE_SLOT_NOT_FOUND);
        }
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime start = slot.getSlotDate().atTime(slot.getStartTime());
        LocalDateTime end = slot.getSlotDate().atTime(slot.getEndTime());
        if (now.isBefore(start)) {
            throw new BusinessException("预约尚未开始，无法完成", ErrorCode.RESERVATION_STATUS_INVALID);
        }
        if (now.isAfter(end)) {
            throw new BusinessException("预约已结束，无法完成", ErrorCode.RESERVATION_STATUS_INVALID);
        }
        applyTransition(reservation, ReservationStatus.COMPLETED);
    }

    /**
     * 校验当前状态并执行流转，成功后按目标状态决定是否回补名额。
     */
    public void applyTransition(Reservation reservation, ReservationStatus target) {
        ReservationStatus current = reservation.getStatus();
        if (!current.canTransitTo(target)) {
            throw new BusinessException(
                    "预约状态不允许从 %s 流转到 %s".formatted(current.name(), target.name()),
                    ErrorCode.RESERVATION_STATUS_INVALID);
        }
        if(!transit(reservation, target)) {
            throw new BusinessException(ErrorCode.RESERVATION_CONCURRENT_MODIFIED);
        }
    }

    /**
     * 条件更新状态，并处理名额回补。返回 false 表示状态已被并发修改。
     */
    public boolean transit(Reservation reservation, ReservationStatus target) {
        int rows = reservationMapper.transit(
                reservation.getReservationId(),
                String.valueOf(reservation.getStatus()),
                target.name(),
                LocalDateTime.now());
        if (rows == 0) {
            throw new BusinessException(ErrorCode.RESERVATION_CONCURRENT_MODIFIED);
        }
        if (target.releasesCapacity()) {
            if(resourceSlotMapper.release(reservation.getSlotId())!=1) {;
                throw new BusinessException("名额回补失败");
            }
            if(waitlistService.promoteNext(reservation.getSlotId()) == true ) {
                log.info("已回补名额并提升候补用户: reservationId={}, slotId={}", reservation.getReservationId(), reservation.getSlotId());
            }
            registerRedisRelease(reservation);
        }
        return true;
    }

    /** 数据库提交后再释放 Redis 占位，避免缓存状态先于事实源发生变化。 */
    public void registerRedisRelease(Reservation reservation) {
        ResourceSlot slot = resourceSlotMapper.selectById(reservation.getSlotId());
        if (slot == null) {
            throw new BusinessException("预约对应的时间段不存在");
        }
        String key = ReservationKeys.slot(slot);
        String token = ReservationGuard.token(reservation.getUserId(), reservation.getRequestId());
        TransactionSynchronizationManager.registerSynchronization(
                new TransactionSynchronization() {
                    @Override
                    public void afterCommit() {
                        guard.release(key, token);
                    }
                });
    }

    // 获取预约实体，若不存在则抛出异常
    public Reservation requireReservation(Long reservationId) {
        Reservation reservation = reservationMapper.selectById(reservationId);
        if (reservation == null) {
            throw new BusinessException(ErrorCode.RESERVATION_NOT_FOUND);
        }
        return reservation;
    }

    /**
     * 校验创建预约请求的合法性，抛出 BusinessException 表示请求不合法
     */
    public void validateCreateRequest(Long userId, ReservationDTO dto) {
        if (userId == null) {
            throw new BusinessException("预约用户不能为空");
        }
        if (dto == null) {
            throw new BusinessException("预约请求不能为空");
        }
        if (dto.getResourceId() == null) {
            throw new BusinessException("研修室 ID 不能为空");
        }
        if (dto.getSlotId() == null) {
            throw new BusinessException("时间段 ID 不能为空");
        }
        if (dto.getRequestId() == null || dto.getRequestId().isBlank()) {
            throw new BusinessException("requestId 不能为空");
        }
        try {
            ReservationKeys.idempotent(userId, dto.getRequestId());
        } catch (IllegalArgumentException e) {
            throw new BusinessException(e.getMessage(), ErrorCode.BAD_REQUEST, e);
        }
    }

    /**
     * 处理过期未签到的预约，回补占用计数。每条预约使用独立短事务提交，避免单条脏数据拖垮整批。
     *
     * @return 处理的预约数量
     */
    @Override
    public int expireUnCheckedInReservations() {
        LocalDateTime now = LocalDateTime.now();
        List<Reservation> expired = reservationMapper.selectExpiredCheckIn(now, TASK_BATCH_SIZE, checkInGraceMinutes);
        int affected = 0;
        for (Reservation reservation : expired) {
            try {
                Boolean handled = transactionTemplate.execute(status -> {
                    int rows = reservationMapper.expireUncheckedIn(
                            reservation.getReservationId(), now, checkInGraceMinutes);
                    if (rows == 1) {
                        // 未签到被发现时时段已经开始：回补占用计数，不再分配给候补。
                        if (resourceSlotMapper.releaseExpired(reservation.getSlotId()) != 1) {
                            throw new BusinessException("回补预约名额失败", ErrorCode.INTERNAL_ERROR);
                        }
                        registerRedisRelease(reservation);
                        return true;
                    }
                    return false;
                });
                if (Boolean.TRUE.equals(handled)) {
                    affected++;
                }
            } catch (RuntimeException e) {
                log.error("定时过期未签到预约失败，跳过该记录: reservationId={}", reservation.getReservationId(), e);
            }
        }
        return affected;
    }

    /**
     * 完成预约
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public ReservationVO completeReservation(Long reservationId, Long aLong, boolean admin) {
        Reservation reservation = requireReservation(reservationId);
        checkOwnership(reservation, aLong, admin);
        doComplete(reservation, admin);
        log.info("预约完成: reservationId={}, userId={}", reservationId, aLong);
        return reservationTxService.toVO(requireReservation(reservationId));
    }

    /**
     * 检查用户是否已经在该时间段的预约中
     * @return true 如果用户已经在预约中，false 否则
     */
    @Override
    public boolean isUserInReservation(Long userId, Long slotId) {
        LambdaQueryWrapper<Reservation> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Reservation::getUserId, userId)
                .eq(Reservation::getSlotId, slotId)
                .eq(Reservation::getStatus, ReservationStatus.CONFIRMED.name());
        return reservationMapper.selectCount(wrapper) > 0;
    }

    /**
     * 根据预约ID获取资源ID
     * @param reservationId 预约ID
     * @return 资源ID
     */
    public long getResourceIdByReservationId(Long reservationId) {
        Reservation reservation = requireReservation(reservationId);
        ResourceSlot slot = resourceSlotMapper.selectById(reservation.getSlotId());
        return slot == null ? null : slot.getResourceId();
    }
}
