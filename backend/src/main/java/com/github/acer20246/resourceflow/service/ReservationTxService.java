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
 * 预约写库事务服务（直接预约与候补递补复用）。
 * 锁顺序固定为先锁时段行（S）再锁用户行（U），避免与递补路径形成反向锁序死锁。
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
     * 在同一事务内创建预约。
     *
     * <p>处理顺序为校验初始状态配置、锁定时段行、锁定用户行、按 {@code requestId} 幂等复查、
     * 校验资源与时段、检查时间重叠、原子扣减名额并写入预约。统一采用时段到用户的锁顺序，
     * 与候补递补路径保持一致，以降低死锁风险。</p>
     *
     * @param userId 预约用户 ID
     * @param dto 预约请求，包含资源、时段、幂等请求 ID 和备注
     * @return 新建预约的详情；幂等命中时返回已存在预约的详情
     * @throws BusinessException 当配置非法、用户不存在或禁用、幂等请求指纹冲突、
     *         资源或时段不可预约、时间重叠、时段已满或唯一键冲突时抛出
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
        User user = userMapper.lockById(userId);
        if (user == null) {
            throw new BusinessException(ErrorCode.USER_NOT_FOUND);
        }
        if (Status.DISABLED == user.getStatus()) {
            throw new BusinessException(ErrorCode.AUTH_USER_DISABLED);
        }
        // 3. 幂等：同一 requestId 直接返回已有预约（必须在 U 锁之后的第一个普通读）
        Reservation duplicated = findByRequestId(userId, dto.getRequestId());
        if (duplicated != null) {
            log.info("幂等命中，requestId={}, reservationId={}", dto.getRequestId(), duplicated.getReservationId());
            return toVOForRequest(duplicated, dto.getResourceId(), dto.getSlotId());
        }
        // 3.1 时段校验：以库中已锁定的数据为准，不信任请求中的日期时间
        Resource resource = validateBookableSlot(slot, dto.getResourceId());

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
        return toVO(reservation, slot, resource);
    }

    /**
     * 读取并校验指定时段是否可预约。
     *
     * @param resourceId 请求中的研修室资源 ID，用于校验时段归属
     * @param slotId 时段 ID
     * @return 数据库中的时段实体，包含真实的日期、时间与状态
     * @throws BusinessException 当时段不存在、归属不匹配、资源或分类停用、
     *         时段状态不可预约、时间数据异常或时段已开始时抛出
     */
    public ResourceSlot loadBookableSlot(Long resourceId, Long slotId) {
        ResourceSlot slot = resourceSlotMapper.selectById(slotId);
        validateBookableSlot(slot, resourceId);
        return slot;
    }

    /**
     * 校验时段及其关联资源是否满足预约条件。
     *
     * <p>校验内容包括时段存在且归属正确、所属资源与分类已启用、时段状态为
     * {@code AVAILABLE} 或 {@code FULL}、日期时间完整且时段尚未开始。</p>
     *
     * @param slot 已读取或已锁定的时段实体
     * @param resourceId 期望的研修室资源 ID
     * @return 已启用的研修室资源实体，供调用方复用，避免重复查询
     * @throws BusinessException 当任一预约前置条件不满足时抛出
     */
    public Resource validateBookableSlot(ResourceSlot slot, Long resourceId) {
        if (slot == null) {
            throw new BusinessException("时间段不存在");
        }
        if (!Objects.equals(slot.getResourceId(), resourceId)) {
            throw new BusinessException("时间段与研修室不匹配");
        }
        Resource resource = requireEnabledResource(slot.getResourceId());
        if (!Objects.equals(slot.getStatus(), ResourceSlotStatus.AVAILABLE) && !Objects.equals(slot.getStatus(), ResourceSlotStatus.FULL)) {
            throw new BusinessException("该时间段不可预约");
        }
        if (slot.getSlotDate() == null || slot.getStartTime() == null || slot.getEndTime() == null) {
            throw new BusinessException("时间段数据异常");
        }
        if (!slot.getSlotDate().atTime(slot.getStartTime()).isAfter(LocalDateTime.now())) {
            throw new BusinessException("不能预约已开始的时间段");
        }
        return resource;
    }

    /**
     * 校验时段是否允许加入候补。
     *
     * <p>除满足资源可预约条件外，时段还必须确实已满，且已预约人数与容量数据完整。
     * 调用方应先持有时段行锁，以避免校验与入队之间出现状态竞态。</p>
     *
     * @param slot 已锁定的时段实体
     * @throws BusinessException 当时段或资源不可用、时段尚未开始、状态不是
     *         {@code FULL} 或实际人数尚未达到容量时抛出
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

    private Resource requireEnabledResource(Long resourceId) {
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
        return resource;
    }
    /**
     * 在幂等命中时校验请求指纹并转换预约视图。
     *
     * <p>同一 {@code requestId} 只能复用于相同资源和时段，防止客户端误用请求 ID 获取不相关结果。</p>
     *
     * @param reservation 数据库中已存在的预约
     * @param resourceId 本次请求中的研修室资源 ID
     * @param slotId 本次请求中的时段 ID
     * @return 已存在预约的详情视图
     * @throws BusinessException 当已有预约的时段或资源与本次请求不一致时抛出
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
     * 将预约实体转换为详情视图，并补充资源名称、时段及签到字段。
     *
     * @param reservation 预约实体
     * @return 预约详情视图；关联时段或资源不存在时，相应展示字段为 {@code null}
     */
    public ReservationVO toVO(Reservation reservation) {
        ResourceSlot slot = reservation.getSlotId() == null
                ? null
                : resourceSlotMapper.selectById(reservation.getSlotId());
        Resource resource = (slot == null || slot.getResourceId() == null)
                ? null
                : resourceMapper.selectById(slot.getResourceId());
        return toVO(reservation, slot, resource);
    }

    private ReservationVO toVO(Reservation reservation, ResourceSlot slot, Resource resource) {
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
     * 计算并填充预约视图的签到截止时间与当前是否可签到。
     *
     * <p>签到窗口从时段开始时刻起，持续配置的宽限分钟数；仅 {@code CONFIRMED} 且未签到的预约
     * 可在该窗口内签到。日期或开始时间缺失时，截止时间为 {@code null} 且不可签到。</p>
     *
     * @param vo 待填充的预约视图
     * @param now 用于判断签到窗口的当前时间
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
     * 按用户 ID 和请求 ID 查找预约，用于数据库层幂等判定。
     *
     * @param userId 用户 ID
     * @param requestId 客户端生成的幂等请求 ID
     * @return 匹配的预约实体；不存在时返回 {@code null}
     */
    public Reservation findByRequestId(Long userId, String requestId) {
        return reservationMapper.selectOne(new LambdaQueryWrapper<Reservation>()
                .eq(Reservation::getUserId, userId)
                .eq(Reservation::getRequestId, requestId)
                .last("LIMIT 1"));
    }

    /**
     * 根据候补记录创建预约。
     *
     * <p>采用与直接预约一致的时段到用户锁顺序，完成用户状态、资源时段、时间重叠、名额和唯一键校验。
     * 新预约关联原候补记录，并使用 {@code WAITLIST:waitlistId} 作为请求 ID。
     * 业务异常不触发外层递补事务回滚，由递补逻辑判断是否跳过当前用户。</p>
     *
     * @param waitlist 待递补的候补记录
     * @return 创建成功的预约实体
     * @throws BusinessException 当用户或资源不可用、时段不可预约、时间重叠、
     *         时段已满或唯一键冲突时抛出
     * @throws IllegalStateException 当唯一键冲突后的名额回滚失败时抛出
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
