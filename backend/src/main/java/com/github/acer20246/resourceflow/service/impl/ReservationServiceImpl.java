package com.github.acer20246.resourceflow.service.impl;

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
import com.github.acer20246.resourceflow.entity.Resource;
import com.github.acer20246.resourceflow.entity.ResourceSlot;
import com.github.acer20246.resourceflow.mapper.ReservationMapper;
import com.github.acer20246.resourceflow.mapper.ResourceMapper;
import com.github.acer20246.resourceflow.mapper.ResourceSlotMapper;
import com.github.acer20246.resourceflow.service.*;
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
import java.time.LocalTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 预约服务实现：Redis 仅作前置削峰与幂等加速（Fail-Open），最终一致性由数据库行锁、条件更新与唯一索引保证。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ReservationServiceImpl implements ReservationService {

    /** 定时任务单批处理上限，避免长事务。 */
    private static final int TASK_BATCH_SIZE = 200;
    /** 定时任务单轮最多拉取批数，防止单次任务执行过长或死循环。 */
    private static final int TASK_MAX_BATCHES = 50;
    /** 分页查询每页最大条数限制，防止大页码导致 OOM 或慢查询。 */
    private static final long MAX_PAGE_SIZE = 100;
    private final OutboxService outboxService;
    /** 预约签到宽限期（分钟），超过该时间未签到的 CONFIRMED 预约会被过期。 */
    @Value("${resourceflow.reservation.check-in-grace-minutes:15}")
    private long checkInGraceMinutes;
    private final ReservationMapper reservationMapper;
    private final ResourceMapper resourceMapper;
    private final ResourceSlotMapper resourceSlotMapper;
    private final ReservationTxService reservationTxService;
    private final ReservationGuard guard;
    private final WaitlistService waitlistService;
    private final TransactionTemplate transactionTemplate;

    @Override
    public ReservationVO getReservationById(Long reservationId, Long userId, boolean admin) {
        Reservation reservation = requireReservation(reservationId);
        if (!admin && !Objects.equals(reservation.getUserId(), userId)) {
            throw new BusinessException(ErrorCode.RESERVATION_FORBIDDEN);
        }
        return reservationTxService.toVO(reservation);
    }

    /** 创建预约编排入口（不开启外层事务，避免固定快照影响内层行锁与重叠校验）。 */
    @Override
    public ReservationVO createReservation(Long userId, ReservationDTO dto) {
        validate(userId, dto);
        String fullKey = ReservationKeys.slotFull(dto.getSlotId());
        String claimKey = ReservationKeys.slotClaim(dto.getSlotId());
        String idemKey = ReservationKeys.idempotent(userId, dto.getRequestId());
        String token = ReservationGuard.token(userId, dto.getRequestId());

        ReservationGuard.EnterOutcome enterOutcome = guard.tryEnter(idemKey, fullKey, claimKey, token);
        switch (enterOutcome.state()) {
            case DONE -> {
                log.info("幂等键已完成，直接返回结果: userId={}, requestId={}", userId, dto.getRequestId());
                return reservationTxService.toVOForRequest(requireReservation(enterOutcome.reservationId()), dto.getResourceId(), dto.getSlotId());
            }
            case IN_PROGRESS -> {
                log.warn("幂等键正在处理中，请勿重复提交: userId={}, requestId={}", userId, dto.getRequestId());
                throw new BusinessException(ErrorCode.RESERVATION_REQUEST_IN_PROGRESS);
            }
            case FULL -> {
                log.info("时段已满，前置拦截: slotId={}, userId={}", dto.getSlotId(), userId);
                throw new BusinessException(ErrorCode.RESERVATION_SLOT_FULL);
            }
            case BUSY -> {
                log.warn("时段抢占锁繁忙，快速拒绝: slotId={}, userId={}, requestId={}", dto.getSlotId(), userId, dto.getRequestId());
                throw new BusinessException(ErrorCode.RESERVATION_REQUEST_IN_PROGRESS);
            }
            case DEGRADED -> log.warn("Redis 前置闸门降级放行: slotId={}, userId={}, requestId={}", dto.getSlotId(), userId, dto.getRequestId());
            case ACQUIRED -> log.info("Redis 前置闸门准入成功: slotId={}, userId={}, requestId={}", dto.getSlotId(), userId, dto.getRequestId());
        }

        boolean acquired = enterOutcome.state() == ReservationGuard.EnterState.ACQUIRED;
        try {
            ReservationVO vo = reservationTxService.create(userId, dto);
            guard.markDone(idemKey, vo.getReservationId());
            if (ReservationStatus.CONFIRMED.equals(vo.getStatus())) {
                guard.markSlotFull(fullKey);
            }
            return vo;
        } catch (RuntimeException e) {
            if (acquired) {
                guard.clear(idemKey, token);
            }
            if (e instanceof BusinessException be && ErrorCode.RESERVATION_SLOT_FULL.equals(be.getCode())) {
                guard.markSlotFull(fullKey);
            }
            throw e;
        } finally {
            if (acquired) {
                guard.releaseClaim(claimKey, token);
            }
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
        String resourceName = escapeLikeKeyword(safeQuery.getResourceName());

        IPage<ReservationVO> resultPage = reservationMapper.getReservation(
                page, null, safeQuery.getStatus(), resourceName, studentNumber, from, to);
        List<ReservationVO> records = resultPage.getRecords() == null ? List.of() : resultPage.getRecords();
        LocalDateTime now = LocalDateTime.now();
        records.forEach(vo -> reservationTxService.fillCheckInFields(vo, now));
        return new PageResult<>(records, resultPage.getCurrent(), resultPage.getSize(), resultPage.getTotal());
    }

    /** 转义 LIKE 查询中的通配符，避免用户输入被当作模式匹配。 */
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
    public ReservationVO cancelReservation(Long reservationId, Long userId, boolean admin) {
        Reservation reservation = requireReservation(reservationId);
        checkOwnership(reservation, userId, admin);
        doCancel(reservation);
        return reservationTxService.toVO(requireReservation(reservationId));
    }

    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public ReservationVO changeStatus(Long reservationId, ReservationStatus targetStatus, Long userId, boolean admin) {
        if (targetStatus == null) {
            throw new BusinessException("预约状态不能为空", ErrorCode.BAD_REQUEST);
        }
        Reservation reservation = requireReservation(reservationId);
        checkOwnership(reservation, userId, admin);
        ReservationStatus current = reservation.getStatus();
        if (!current.canTransitTo(targetStatus)) {
            throw new BusinessException(
                    "预约状态不允许从 %s 流转到 %s".formatted(current.name(), targetStatus.name()),
                    ErrorCode.RESERVATION_STATUS_INVALID);
        }
        switch (targetStatus) {
            case CANCELLED -> doCancel(reservation);
            case COMPLETED -> doComplete(reservation, admin);
            case EXPIRED -> throw new BusinessException(
                    "EXPIRED 状态仅由系统超时自动流转，不支持手动设置",
                    ErrorCode.RESERVATION_STATUS_INVALID);
            default -> throw new BusinessException(ErrorCode.RESERVATION_STATUS_INVALID);
        }
        return reservationTxService.toVO(requireReservation(reservationId));
    }

    @Override
    public int completeFinishedReservations() {
        LocalDateTime now = LocalDateTime.now();
        LocalTime targetTime = now.toLocalTime();
        LocalDate targetDate = now.toLocalDate();
        int affected = 0;
        long lastId = 0L;
        for (int batchIndex = 0; batchIndex < TASK_MAX_BATCHES; batchIndex++) {
            List<Reservation> finished = reservationMapper.selectFinishedConfirmed(
                    targetDate, targetTime, lastId, TASK_BATCH_SIZE);
            if (finished == null || finished.isEmpty()) {
                break;
            }
            Long tailId = finished.getLast().getReservationId();
            if (tailId != null) {
                lastId = tailId;
            }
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
            if (finished.size() < TASK_BATCH_SIZE) {
                break;
            }
        }
        return affected;
    }

    /** 确认到场：仅 CONFIRMED 且未签到的预约可签到，需在时段开始后、宽限期截止前完成（通过条件更新防并发重复签到）。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean checkInReservation(Long reservationId, Long userId , boolean admin) {
        Reservation reservation = requireReservation(reservationId);
        log.info("预约签到: reservationId={}, userId={}", reservationId, userId);
        if (!Objects.equals(reservation.getStatus(), ReservationStatus.CONFIRMED)) {
            throw new BusinessException(ErrorCode.RESERVATION_STATUS_INVALID);
        }
        if(!Objects.equals(reservation.getUserId(),userId)&&!admin) {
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
        log.info("预约签到成功: reservationId={}, userId={}", reservationId, userId);
        return true;
    }

    /**
     * 检查当前用户是否有权操作指定预约。
     *
     * @param reservation 目标预约
     * @param userId 当前操作用户 ID
     * @param admin 是否以管理员身份操作
     * @throws BusinessException 当普通用户尝试操作他人预约时抛出
     */
    public void checkOwnership(Reservation reservation, Long userId, boolean admin) {
        if (!admin && !Objects.equals(reservation.getUserId(), userId)) {
            log.error("无权操作他人的预约");
            throw new BusinessException(ErrorCode.RESERVATION_FORBIDDEN);
        }
    }

    /**
     * 执行取消预约的前置校验与状态流转。
     *
     * <p>仅状态机允许且未签到、尚未开始的 {@code CONFIRMED} 预约可取消。</p>
     *
     * @param reservation 待取消的预约
     * @throws BusinessException 当状态不允许、已签到、时段不存在、预约已开始或发生并发修改时抛出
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
     * 执行完成预约的前置校验与状态流转。
     *
     * <p>普通用户必须已签到，管理员可跳过签到要求；当前时间必须处于时段开始与结束之间。</p>
     *
     * @param reservation 待完成的预约
     * @param admin 是否以管理员身份操作
     * @throws BusinessException 当预约状态不允许、未签到、时段不存在、尚未开始、
     *         已经结束或发生并发修改时抛出
     */
    public void doComplete(Reservation reservation, boolean admin) {
        if (!ReservationStatus.CONFIRMED.equals(reservation.getStatus())) {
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
     * 校验状态机并执行预约状态流转。
     *
     * @param reservation 待流转的预约
     * @param target 目标状态
     * @throws BusinessException 当状态机不允许该流转或数据库记录已被并发修改时抛出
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
     * 通过条件更新流转预约状态，并按目标状态处理名额与候补。
     *
     * <p>目标状态释放容量时，回补时段名额并尝试递补队首候补；没有用户被递补时，
     * 注册事务提交后的 Redis 已满标记清理。</p>
     *
     * @param reservation 待流转的预约
     * @param target 目标状态
     * @return 状态更新及后续名额处理成功时返回 {@code true}
     * @throws BusinessException 当状态已被并发修改或名额回补失败时抛出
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
            if(resourceSlotMapper.release(reservation.getSlotId())!=1) {
                throw new BusinessException("名额回补失败");
            }
            boolean promoted = waitlistService.promoteNext(reservation.getSlotId());
            if(promoted) {
                log.info("已回补名额并提升候补用户: reservationId={}, slotId={}", reservation.getReservationId(), reservation.getSlotId());
            }else{
                registerSlotFullEvict(reservation.getSlotId());
            }
        }
        return true;
    }

    /**
     * 注册事务提交后的时段已满标记清理，避免缓存状态先于数据库事实源变化。
     *
     * @param slotId 时段 ID
     * @throws BusinessException 当时段不存在时抛出
     * @throws IllegalStateException 当当前线程未开启事务同步、无法注册提交回调时抛出
     */
    public void registerSlotFullEvict(Long slotId) {
        ResourceSlot slot = resourceSlotMapper.selectById(slotId);
        if (slot == null) {
            throw new BusinessException("预约对应的时间段不存在");
        }
        String fullKey = ReservationKeys.slotFull(slotId);
        TransactionSynchronizationManager.registerSynchronization(
                new TransactionSynchronization() {
                    @Override
                    public void afterCommit() {
                        guard.evictSlotFull(fullKey);
                    }
                });
    }

    /**
     * 按 ID 获取预约。
     *
     * @param reservationId 预约 ID
     * @return 预约实体
     * @throws BusinessException 当预约不存在时抛出，错误码为 {@code RESERVATION_NOT_FOUND}
     */
    public Reservation requireReservation(Long reservationId) {
        Reservation reservation = reservationMapper.selectById(reservationId);
        if (reservation == null) {
            throw new BusinessException(ErrorCode.RESERVATION_NOT_FOUND);
        }
        return reservation;
    }

    /**
     * 校验创建预约请求的必填字段与幂等请求 ID 格式。
     *
     * @param userId 预约用户 ID
     * @param dto 预约请求
     * @throws BusinessException 当用户、请求对象、资源 ID、时段 ID 或请求 ID 缺失，
     *         或请求 ID 不符合 Redis 键格式约束时抛出
     */
    public void validate(Long userId, ReservationDTO dto) {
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

    /** 处理过期未签到的预约并回补占用计数（单条独立短事务提交）。 */
    @Override
    public int expireUnCheckedInReservations() {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime target = now.minusMinutes(checkInGraceMinutes);
        LocalDate targetDate = target.toLocalDate();
        LocalTime targetTime = target.toLocalTime();
        int affected = 0;
        long lastId = 0L;
        for (int batchIndex = 0; batchIndex < TASK_MAX_BATCHES; batchIndex++) {
            List<Reservation> expired = reservationMapper.selectExpiredCheckIn(
                    targetDate, targetTime, lastId, TASK_BATCH_SIZE);
            if (expired == null || expired.isEmpty()) {
                break;
            }
            Long tailId = expired.getLast().getReservationId();
            if (tailId != null) {
                lastId = tailId;
            }
            for (Reservation reservation : expired) {
                try {
                    Boolean handled = transactionTemplate.execute(status -> {
                        int rows = reservationMapper.expireUncheckedIn(
                                targetDate, targetTime, reservation.getReservationId(), now);
                        if (rows == 1) {
                            if (resourceSlotMapper.releaseExpired(reservation.getSlotId()) != 1) {
                                throw new BusinessException("回补预约名额失败", ErrorCode.INTERNAL_ERROR);
                            }
                            expireOutboxEvent(reservation.getReservationId(), reservation.getUserId(), reservation.getSlotId());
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
            if (expired.size() < TASK_BATCH_SIZE) {
                break;
            }
        }
        return affected;
    }
    /** 完成预约：普通用户需已签到，管理员可跳过；当前时间须处于时段范围内。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public ReservationVO completeReservation(Long reservationId, Long userId, boolean admin) {
        Reservation reservation = requireReservation(reservationId);
        checkOwnership(reservation, userId, admin);
        doComplete(reservation, admin);
        log.info("预约完成: reservationId={}, userId={}", reservationId, userId);
        return reservationTxService.toVO(requireReservation(reservationId));
    }

    /**
     * 发送过期预约未签到事件到 Outbox 本地消息表，并快照研修室与时段信息。
     */
    public void expireOutboxEvent(Long reservationId, Long userId, Long slotId) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("userId", userId);
        payload.put("reservationId", reservationId);
        payload.put("slotId", slotId);
        outboxService.publish(
                "RESERVATION_EXPIRED:" + reservationId,
                "RESERVATION_EXPIRED",
                payload);
    }
}
