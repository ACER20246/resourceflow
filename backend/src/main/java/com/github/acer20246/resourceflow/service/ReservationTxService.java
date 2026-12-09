package com.github.acer20246.resourceflow.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.github.acer20246.resourceflow.common.enums.ErrorCode;
import com.github.acer20246.resourceflow.common.enums.ReservationStatus;
import com.github.acer20246.resourceflow.common.enums.ResourceSlotStatus;
import com.github.acer20246.resourceflow.common.enums.Status;
import com.github.acer20246.resourceflow.common.exception.BusinessException;
import com.github.acer20246.resourceflow.dto.ReservationDTO;
import com.github.acer20246.resourceflow.entity.*;
import com.github.acer20246.resourceflow.mapper.CategoryMapper;
import com.github.acer20246.resourceflow.mapper.ReservationMapper;
import com.github.acer20246.resourceflow.mapper.ResourceMapper;
import com.github.acer20246.resourceflow.mapper.ResourceSlotMapper;
import com.github.acer20246.resourceflow.mapper.UserMapper;
import com.github.acer20246.resourceflow.vo.ReservationVO;
import com.github.acer20246.resourceflow.vo.SlotConflictVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * 预约写库事务服务。
 *
 * <p>把「锁时段行 → 锁用户行 → 幂等复查 → 时段校验 → 时间重叠校验 → 原子扣减名额 → 落库」
 * 这些必须在同一事务内完成的操作集中在此类，供直接预约和候补递补复用。</p>
 *
 * <p>锁顺序固定为：先锁时段行（S），再锁用户行（U）。所有创建入口都遵守该顺序，
 * 避免与递补路径形成反向加锁而死锁。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ReservationTxService {


    @Value("${resourceflow.reservation.check-in-grace-minutes:15}")
    private long checkInGraceMinutes;

    private final ReservationMapper reservationMapper;
    private final ResourceSlotMapper resourceSlotMapper;
    private final ResourceMapper resourceMapper;
    private final CategoryMapper categoryMapper;
    private final UserMapper userMapper;

    @Value("${resourceflow.reservation.initial-status:CONFIRMED}")
    private String initialStatus;

    /**
     * 创建预约写库：时段行锁 → 用户行锁 → 幂等复查 → 时段校验 → 时间重叠 → 原子扣减 → 落库。
     * 这些操作必须在同一事务内完成，不能拆到外层。
     *
     * @param userId 预约用户 ID
     * @param dto    预约请求
     * @return 新建或幂等命中的预约视图
     */
    @Transactional(rollbackFor = Exception.class)
    public ReservationVO create(Long userId, ReservationDTO dto){
        // 0. 校验初始状态配置是否合法
        ReservationStatus target = ReservationStatus.of(initialStatus);
        if (!target.isOccupying()) {
            throw new BusinessException("预约初始状态配置非法: " + initialStatus);
        }
        // 1. 先锁时段行 S：所有预约创建入口统一按 S -> U 的顺序加锁，避免与递补路径形成反向锁序
        ResourceSlot slot = resourceSlotMapper.selectByIdForUpdate(dto.getSlotId());

        // 2. 再锁用户行 U：同一用户的并发预约在此串行化，否则时间重叠校验会被并发绕过
        if (userMapper.lockById(userId) == null) {
            throw new BusinessException(ErrorCode.USER_NOT_FOUND);
        }
        // 3. 幂等：同一 requestId 直接返回已有预约（必须在 U 锁之后的第一个普通读）
        Reservation duplicated = findByRequestId(userId, dto.getRequestId());
        if (duplicated != null) {
            log.info("幂等命中，requestId={}, reservationId={}", dto.getRequestId(), duplicated.getReservationId());
            return toVOForRequest(duplicated, dto.getResourceId(), dto.getSlotId());
        }
        // 3.1 时段校验：以库中已锁定的数据为准，不信任请求中的日期时间
        validateBookableSlot(slot, dto.getResourceId());

        // 4. 时间重叠校验：同一用户同一天内，活跃预约的时间区间不能相交
        SlotConflictVO conflict = reservationMapper.selectUserOverlaps(
                userId,
                slot.getSlotDate(),
                slot.getStartTime(),
                slot.getEndTime(),
                null,
                ReservationStatus.occupyingNames());
        if (conflict != null) {
            throw new BusinessException(ErrorCode.RESERVATION_OVERLAP);
        }
        // 5. 原子扣减名额，失败说明已被抢完
        if (resourceSlotMapper.tryOccupy(slot.getSlotId()) == 0) {
            throw new BusinessException(ErrorCode.RESERVATION_SLOT_FULL);
        }
        // 6. 落库
        LocalDateTime now = LocalDateTime.now();
        Reservation reservation = new Reservation();
        reservation.setUserId(userId);
        reservation.setSlotId(slot.getSlotId());
        reservation.setRequestId(dto.getRequestId());
        reservation.setRemark(dto.getRemark());
        reservation.setStatus(target);
        // 活跃键直接存 slot_id：配合 uk_reservations_active_key，物理层保证同一时段最多 1 笔有效预约
        reservation.setActiveKey(String.valueOf(slot.getSlotId()));
        reservation.setCreatedAt(now);
        reservation.setUpdatedAt(now);
        try {
            reservationMapper.insert(reservation);
        } catch (DuplicateKeyException e) {
            log.warn("预约唯一键冲突，视为重复提交: userId={}, slotId={}", userId, slot.getSlotId());
            throw new BusinessException(ErrorCode.RESERVATION_OVERLAP);
        }
        log.info("创建预约成功: reservationId={}, userId={}, slotId={}",
                reservation.getReservationId(), userId, slot.getSlotId());
        return toVO(reservation);
    }

    /**
     * 读取并校验时间段是否可预约，返回数据库中的真实时段数据。
     *
     * @param resourceId 研修室 ID
     * @param slotId     时间段 ID
     * @return 通过校验的时间段
     */
    public ResourceSlot loadBookableSlot(Long resourceId, Long slotId) {
        ResourceSlot slot = resourceSlotMapper.selectById(slotId);
        validateBookableSlot(slot, resourceId);
        return slot;
    }
    /**
     * 校验时间段可预约：存在、属于该研修室、所属研修室与分类均已启用、尚未开始。
     *
     * @param slot       时间段，为空视为不存在
     * @param resourceId 期望所属的研修室 ID
     */
    public void validateBookableSlot(ResourceSlot slot, Long resourceId) {
        if (slot == null) {
            throw new BusinessException("时间段不存在");
        }
        if (!Objects.equals(slot.getResourceId(), resourceId)) {
            throw new BusinessException("时间段与研修室不匹配");
        }
        requireEnabledResource(slot.getResourceId());
        if (!Objects.equals(slot.getStatus(), ResourceSlotStatus.AVAILABLE) && !Objects.equals(slot.getStatus(), ResourceSlotStatus.FULL)) {
            throw new BusinessException("该时间段不可预约");
        }
        if (slot.getSlotDate() == null || slot.getStartTime() == null || slot.getEndTime() == null) {
            throw new BusinessException("时间段数据异常");
        }
        if (!slot.getSlotDate().atTime(slot.getStartTime()).isAfter(LocalDateTime.now())) {
            throw new BusinessException("不能预约已开始的时间段");
        }
    }

    /**
     * 候补只允许用于已启用研修室中尚未开始且确实已满的时段。
     * 调用方应已持有对应时段行锁，避免校验与排队之间库存发生变化。
     *
     * @param slot 时间段
     */
    public void validateWaitlistSlot(ResourceSlot slot) {
        if (slot == null) {
            throw new BusinessException(ErrorCode.RESOURCE_NOT_FOUND);
        }
        validateBookableSlot(slot, slot.getResourceId());
        if (!Objects.equals(slot.getStatus(), ResourceSlotStatus.FULL)
                || slot.getBookingCapacity() == null
                || slot.getReservedCount() == null
                || slot.getReservedCount() < slot.getBookingCapacity()) {
            throw new BusinessException("该时段尚未约满，无需加入候补");
        }
    }

    private void requireEnabledResource(Long resourceId) {
        Resource resource = resourceMapper.selectById(resourceId);
        if (resource == null) {
            throw new BusinessException(ErrorCode.RESOURCE_NOT_FOUND);
        }
        if (!Objects.equals(resource.getStatus(), Status.ENABLED)) {
            throw new BusinessException("研修室已停用，不能预约或加入候补");
        }
        Category category = categoryMapper.selectById(resource.getCategoryId());
        if (category == null) {
            throw new BusinessException(ErrorCode.CATEGORY_NOT_FOUND);
        }
        if (!Objects.equals(category.getStatus(), Status.ENABLED)) {
            throw new BusinessException("所属分类已停用，不能预约或加入候补", ErrorCode.BAD_REQUEST);
        }
    }

    /**
     * 将冲突信息格式化为便于提示的字符串。
     *
     * @param conflict 冲突信息
     * @return 形如“资源名 开始时间-结束时间”的描述
     */
    public String describeConflict(SlotConflictVO conflict) {
        String resourceName = conflict.getResourceName() == null ? "已有预约" : conflict.getResourceName();
        return "%s %s-%s".formatted(resourceName, conflict.getStartTime(), conflict.getEndTime());
    }

    /**
     * 幂等命中时校验请求指纹，防止同一 requestId 被误用于其他资源或时段。
     *
     * @param reservation 已存在的预约
     * @param resourceId  本次请求的研修室 ID
     * @param slotId      本次请求的时间段 ID
     * @return 预约视图
     */
    public ReservationVO toVOForRequest(Reservation reservation, Long resourceId, Long slotId) {
        if (!Objects.equals(reservation.getSlotId(), slotId)) {
            throw new BusinessException(ErrorCode.RESERVATION_REQUEST_CONFLICT);
        }
        ReservationVO vo = toVO(reservation);
        if (!Objects.equals(vo.getResourceId(), resourceId)) {
            throw new BusinessException(ErrorCode.RESERVATION_REQUEST_CONFLICT);
        }
        return vo;
    }

    /**
     * 将 Reservation 实体转换为 VO，并补充资源名称、时段日期时间及签到相关字段。
     *
     * @param reservation 预约实体
     * @return 预约视图
     */
    public ReservationVO toVO(Reservation reservation) {
        ResourceSlot slot = reservation.getSlotId() == null
                ? null
                : resourceSlotMapper.selectById(reservation.getSlotId());
        Resource resource = (slot == null || slot.getResourceId() == null)
                ? null
                : resourceMapper.selectById(slot.getResourceId());
        ReservationVO vo = ReservationVO.builder()
                .reservationId(reservation.getReservationId())
                .userId(reservation.getUserId())
                .resourceId(slot == null ? null : slot.getResourceId())
                .resourceName(resource == null ? null : resource.getName())
                .slotId(reservation.getSlotId())
                .slotDate(slot == null ? null : slot.getSlotDate())
                .startTime(slot == null ? null : slot.getStartTime())
                .endTime(slot == null ? null : slot.getEndTime())
                .status(reservation.getStatus())
                .remark(reservation.getRemark())
                .createdAt(reservation.getCreatedAt())
                .cancelledAt(reservation.getCancelledAt())
                .completedAt(reservation.getCompletedAt())
                .expiredAt(reservation.getExpiredAt())
                .checkedInAt(reservation.getCheckedInAt())
                .build();
        fillCheckInFields(vo, LocalDateTime.now());
        return vo;
    }

    /**
     * 统一计算并填充签到截止时间与当前是否可签到，避免在 SQL 中耦合配置项与业务规则。
     *
     * @param vo  预约视图
     * @param now 当前时间，由调用方统一传入以保证同批数据判定一致
     */
    public void fillCheckInFields(ReservationVO vo, LocalDateTime now) {
        if (vo.getSlotDate() == null || vo.getStartTime() == null) {
            vo.setCheckinDeadline(null);
            vo.setCanCheckIn(false);
            return;
        }
        LocalDateTime start = vo.getSlotDate().atTime(vo.getStartTime());
        LocalDateTime deadline = start.plusMinutes(checkInGraceMinutes);
        vo.setCheckinDeadline(deadline);
        boolean canCheckIn = ReservationStatus.CONFIRMED.equals(vo.getStatus())
                && vo.getCheckedInAt() == null
                && !now.isBefore(start)
                && !now.isAfter(deadline);
        vo.setCanCheckIn(canCheckIn);
    }

    /**
     * 按用户 ID 和 requestId 查找预约，用于幂等判定。
     *
     * @param userId    用户 ID
     * @param requestId 请求幂等 ID
     * @return 已存在的预约，不存在时返回 null
     */
    public Reservation findByRequestId(Long userId, String requestId) {
        return reservationMapper.selectOne(new LambdaQueryWrapper<Reservation>()
                .eq(Reservation::getUserId, userId)
                .eq(Reservation::getRequestId, requestId)
                .last("LIMIT 1"));
    }

    /**
     * 从候补记录创建预约，锁顺序同样为时段行 → 用户行。
     *
     * <p>候补用户已停用、时段冲突或名额被抢完时抛出业务异常；业务异常不回滚外层事务，
     * 由候补递补逻辑将其标记为跳过后继续处理下一位。</p>
     *
     * @param waitlist 候补实体
     * @return 新建的预约
     */
    @Transactional(rollbackFor = Exception.class, noRollbackFor = BusinessException.class)
    public Reservation createFromWaitlist(Waitlist waitlist) {
        Long userId = waitlist.getUserId();
        Long slotId = waitlist.getSlotId();
        ResourceSlot slot = resourceSlotMapper.selectByIdForUpdate(slotId);
        User user = userMapper.lockById(userId);
        if (user == null) {
            throw new BusinessException(ErrorCode.USER_NOT_FOUND);
        }
        if (Status.DISABLED == user.getStatus()) {
            throw new BusinessException(ErrorCode.AUTH_USER_DISABLED);
        }
        validateBookableSlot(slot, slot == null ? null : slot.getResourceId());
        SlotConflictVO conflict = reservationMapper.selectUserOverlaps(
                userId,
                slot.getSlotDate(),
                slot.getStartTime(),
                slot.getEndTime(),
                null,
                ReservationStatus.occupyingNames());
        if(conflict != null) {
            throw new BusinessException(ErrorCode.RESERVATION_OVERLAP);
        }
        if (resourceSlotMapper.tryOccupy(slotId) == 0) {
            throw new BusinessException(ErrorCode.RESERVATION_SLOT_FULL);
        }
        LocalDateTime now = LocalDateTime.now();

        Reservation reservation = new Reservation();
        reservation.setUserId(userId);
        reservation.setSlotId(slot.getSlotId());
        reservation.setSourceWaitlistId(waitlist.getWaitlistId());
        reservation.setRequestId("WAITLIST:" + waitlist.getWaitlistId());
        // 活跃键直接存 slot_id：配合 uk_reservations_active_key，物理层保证同一时段最多 1 笔有效预约
        reservation.setActiveKey(String.valueOf(slot.getSlotId()));
        reservation.setStatus(ReservationStatus.CONFIRMED);
        reservation.setCreatedAt(now);
        reservation.setUpdatedAt(now);
        try {
            reservationMapper.insert(reservation);
        } catch (DuplicateKeyException e) {
            log.warn("预约唯一键冲突，视为重复提交: userId={}, slotId={}", userId, slot.getSlotId());
            if (resourceSlotMapper.release(slotId) != 1) {
                throw new IllegalStateException("重复预约后的名额回滚失败", e);
            }
            throw new BusinessException(ErrorCode.RESERVATION_OVERLAP);
        }
        return reservation;
    }
}
