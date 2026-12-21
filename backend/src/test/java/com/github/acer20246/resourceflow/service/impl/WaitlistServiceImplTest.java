package com.github.acer20246.resourceflow.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.acer20246.resourceflow.common.enums.ErrorCode;
import com.github.acer20246.resourceflow.common.enums.ResourceSlotStatus;
import com.github.acer20246.resourceflow.common.enums.WaitlistStatus;
import com.github.acer20246.resourceflow.common.exception.BusinessException;
import com.github.acer20246.resourceflow.common.result.PageResult;
import com.github.acer20246.resourceflow.dto.WaitlistAdminQueryDTO;
import com.github.acer20246.resourceflow.dto.WaitlistDTO;
import com.github.acer20246.resourceflow.entity.Reservation;
import com.github.acer20246.resourceflow.entity.ResourceSlot;
import com.github.acer20246.resourceflow.entity.User;
import com.github.acer20246.resourceflow.entity.Waitlist;
import com.github.acer20246.resourceflow.mapper.ReservationMapper;
import com.github.acer20246.resourceflow.mapper.ResourceSlotMapper;
import com.github.acer20246.resourceflow.mapper.UserMapper;
import com.github.acer20246.resourceflow.mapper.WaitlistMapper;
import com.github.acer20246.resourceflow.service.OutboxService;
import com.github.acer20246.resourceflow.service.ReservationTxService;
import com.github.acer20246.resourceflow.vo.SlotConflictVO;
import com.github.acer20246.resourceflow.vo.WaitListDetailVO;
import com.github.acer20246.resourceflow.vo.WaitlistVO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 候补状态流转测试。
 *
 * <p>核心回归点：CANCELLED / PROMOTED / EXPIRED 都不能通过 {@code updateById} 修改。
 * MyBatis-Plus 默认忽略 null 字段，实体的 {@code setActiveKey(null)} 不会写库，
 * 唯一键 {@code uk_waitlists_active_key} 会一直被占用，用户取消后无法再次排队。</p>
 */
@ExtendWith(MockitoExtension.class)
class WaitlistServiceImplTest {

    private static final Long USER_ID = 20001L;
    private static final Long OTHER_USER_ID = 20002L;
    private static final Long SLOT_ID = 30001L;
    private static final Long WAITLIST_ID = 40001L;
    @Mock
    private ResourceSlotMapper resourceSlotMapper;

    @Mock
    private WaitlistMapper waitlistMapper;

    @Mock
    private ReservationTxService reservationTxService;

    @Mock
    private UserMapper userMapper;

    @Mock
    private ReservationMapper reservationMapper;

    @Mock
    private OutboxService outboxEventService;

    @InjectMocks
    private WaitlistServiceImpl waitlistService;

    // ── 加入候补：持久化幂等与可约性 ─────────────────────────────

    @Test
    @DisplayName("加入候补：历史记录已取消时仍返回原结果，不再校验时段")
    void joinReturnsPersistedResultBeforeSlotValidation() {
        Waitlist existing = waitlist(USER_ID, "CANCELLED");
        when(waitlistMapper.selectOne(any())).thenReturn(existing);

        WaitlistVO result = waitlistService.joinWaitlist(
                new WaitlistDTO(SLOT_ID, existing.getRequestId()), USER_ID);

        assertThat(result.getWaitlistId()).isEqualTo(WAITLIST_ID);
        assertThat(result.getStatus()).isEqualTo(WaitlistStatus.CANCELLED);
        verify(resourceSlotMapper, never()).selectByIdForUpdate(anyLong());
        verify(reservationTxService, never()).validateWaitlistSlot(any());
    }

    @Test
    @DisplayName("加入候补：取得时段锁后先复查历史结果，再校验当前状态")
    void joinRechecksIdempotencyBeforeValidatingLockedSlot() {
        Waitlist existing = waitlist(USER_ID, "CANCELLED");
        ResourceSlot lockedSlot = futureSlot();
        when(resourceSlotMapper.selectByIdForUpdate(SLOT_ID)).thenReturn(lockedSlot);
        when(waitlistMapper.selectOne(any())).thenReturn(null, existing);

        WaitlistVO result = waitlistService.joinWaitlist(
                new WaitlistDTO(SLOT_ID, existing.getRequestId()), USER_ID);

        assertThat(result.getWaitlistId()).isEqualTo(WAITLIST_ID);
        assertThat(result.getStatus()).isEqualTo(WaitlistStatus.CANCELLED);
        verify(resourceSlotMapper).selectByIdForUpdate(SLOT_ID);
        verify(reservationTxService, never()).validateWaitlistSlot(any());
    }

    @Test
    @DisplayName("加入候补：相同 requestId 用于其他时段时返回幂等冲突")
    void joinRejectsReusedRequestIdForAnotherSlot() {
        Waitlist existing = waitlist(USER_ID, "WAITING");
        when(waitlistMapper.selectOne(any())).thenReturn(existing);

        assertThatThrownBy(() -> waitlistService.joinWaitlist(
                new WaitlistDTO(SLOT_ID + 1, existing.getRequestId()), USER_ID))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getCode())
                .isEqualTo(ErrorCode.WAITLIST_REQUEST_CONFLICT);

        verify(resourceSlotMapper, never()).selectByIdForUpdate(anyLong());
    }

    @Test
    @DisplayName("加入候补：新请求在已满且未来的时段中成功排队")
    void joinCreatesWaitlistForFullFutureSlot() {
        ResourceSlot slot = futureSlot();
        slot.setReservedCount(1);
        when(resourceSlotMapper.selectByIdForUpdate(SLOT_ID)).thenReturn(slot);
        when(waitlistMapper.selectMaxQueueNo(SLOT_ID)).thenReturn(1);
        when(waitlistMapper.insert(any(Waitlist.class))).thenReturn(1);

        WaitlistVO result = waitlistService.joinWaitlist(
                new WaitlistDTO(SLOT_ID, "req-new-join"), USER_ID);

        assertThat(result.getSlotId()).isEqualTo(SLOT_ID);
        assertThat(result.getStatus()).isEqualTo(WaitlistStatus.WAITING);
        assertThat(result.getQueueNo()).isEqualTo(1);
        verify(reservationTxService).validateWaitlistSlot(slot);
    }

    @Test
    @DisplayName("加入候补：唯一键冲突后重新读取并返回已提交结果")
    void joinRecoversPersistedResultAfterDuplicateKey() {
        ResourceSlot slot = futureSlot();
        slot.setReservedCount(1);
        Waitlist existing = waitlist(USER_ID, "WAITING");
        when(resourceSlotMapper.selectByIdForUpdate(SLOT_ID)).thenReturn(slot);
        when(waitlistMapper.selectOne(any())).thenReturn(null, null, existing);
        when(waitlistMapper.selectMaxQueueNo(SLOT_ID)).thenReturn(1);
        when(waitlistMapper.insert(any(Waitlist.class)))
                .thenThrow(new DuplicateKeyException("duplicate requestId"));

        WaitlistVO result = waitlistService.joinWaitlist(
                new WaitlistDTO(SLOT_ID, existing.getRequestId()), USER_ID);

        assertThat(result.getWaitlistId()).isEqualTo(WAITLIST_ID);
        verify(reservationTxService).validateWaitlistSlot(slot);
    }

    @Test
    @DisplayName("加入候补：同一天存在时间重叠的预约时拒绝入队")
    void joinRejectsWhenUserHasOverlappingReservation() {
        ResourceSlot slot = futureSlot();
        when(resourceSlotMapper.selectByIdForUpdate(SLOT_ID)).thenReturn(slot);
        when(reservationMapper.selectUserOverlaps(eq(USER_ID), eq(slot.getSlotDate()),
                eq(slot.getStartTime()), eq(slot.getEndTime()), isNull(), any()))
                .thenReturn(new SlotConflictVO());

        assertThatThrownBy(() -> waitlistService.joinWaitlist(
                new WaitlistDTO(SLOT_ID, "req-overlap"), USER_ID))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getCode())
                .isEqualTo(ErrorCode.RESERVATION_OVERLAP);

        verify(waitlistMapper, never()).insert(any(Waitlist.class));
    }

    @Test
    @DisplayName("加入候补：达到单用户最大活跃候补上限时拒绝入队")
    void joinRejectsWhenActiveWaitlistLimitReached() {
        ResourceSlot slot = futureSlot();
        when(resourceSlotMapper.selectByIdForUpdate(SLOT_ID)).thenReturn(slot);
        when(waitlistMapper.selectCount(any())).thenReturn(0L, 3L);

        assertThatThrownBy(() -> waitlistService.joinWaitlist(
                new WaitlistDTO(SLOT_ID, "req-limit"), USER_ID))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getCode())
                .isEqualTo(ErrorCode.BAD_REQUEST);

        verify(waitlistMapper, never()).insert(any(Waitlist.class));
    }

    @Test
    @DisplayName("加入候补：active_key 并发唯一键冲突时返回 409 已加入而非 500")
    void joinReturnsAlreadyJoinedWhenActiveKeyDuplicates() {
        ResourceSlot slot = futureSlot();
        when(resourceSlotMapper.selectByIdForUpdate(SLOT_ID)).thenReturn(slot);
        when(waitlistMapper.selectOne(any())).thenReturn(null);
        when(waitlistMapper.selectCount(any())).thenReturn(0L, 0L, 1L);
        when(waitlistMapper.selectMaxQueueNo(SLOT_ID)).thenReturn(1);
        when(waitlistMapper.insert(any(Waitlist.class)))
                .thenThrow(new DuplicateKeyException("uk_waitlists_active_key"));

        assertThatThrownBy(() -> waitlistService.joinWaitlist(
                new WaitlistDTO(SLOT_ID, "req-dup-active-key"), USER_ID))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getCode())
                .isEqualTo(ErrorCode.WAITLIST_ALREADY_JOINED);
    }

    // ── 取消候补 ────────────────────────────────────────────────

    @Test
    @DisplayName("取消候补：走条件更新，不再用 updateById 修改实体")
    void cancelUsesConditionalUpdate() {
        when(waitlistMapper.selectById(WAITLIST_ID)).thenReturn(waitlist(USER_ID, "WAITING"));
        when(waitlistMapper.cancelWaiting(eq(WAITLIST_ID), eq(USER_ID), any(LocalDateTime.class)))
                .thenReturn(1);

        waitlistService.cancelWaitlist(WAITLIST_ID, USER_ID);

        // 条件更新由 SQL 显式写 active_key = NULL，实体更新会丢掉 null 字段
        verify(waitlistMapper).cancelWaiting(eq(WAITLIST_ID), eq(USER_ID), any(LocalDateTime.class));
        verify(waitlistMapper, never()).updateById(any(Waitlist.class));
    }

    @Test
    @DisplayName("取消候补：已被递补的记录不再允许取消")
    void cancelPromotedIsRejected() {
        when(waitlistMapper.selectById(WAITLIST_ID)).thenReturn(waitlist(USER_ID, "PROMOTED"));

        assertThatThrownBy(() -> waitlistService.cancelWaitlist(WAITLIST_ID, USER_ID))
                .isInstanceOf(BusinessException.class)
                .hasMessage(ErrorCode.WAITLIST_STATUS_INVALID.getMessage());

        verify(waitlistMapper, never()).cancelWaiting(anyLong(), anyLong(), any(LocalDateTime.class));
        verify(waitlistMapper, never()).updateById(any(Waitlist.class));
    }

    @Test
    @DisplayName("取消候补：不能取消他人的候补")
    void cancelOthersWaitlistIsRejected() {
        when(waitlistMapper.selectById(WAITLIST_ID)).thenReturn(waitlist(USER_ID, "WAITING"));

        assertThatThrownBy(() -> waitlistService.cancelWaitlist(WAITLIST_ID, OTHER_USER_ID))
                .isInstanceOf(BusinessException.class)
                .hasMessage(ErrorCode.WAITLIST_NOT_FOUND.getMessage());

        verify(waitlistMapper, never()).cancelWaiting(anyLong(), anyLong(), any(LocalDateTime.class));
    }

    @Test
    @DisplayName("取消候补：条件更新影响 0 行说明状态被并发修改")
    void cancelWhenConcurrentlyModified() {
        when(waitlistMapper.selectById(WAITLIST_ID)).thenReturn(waitlist(USER_ID, "WAITING"));
        when(waitlistMapper.cancelWaiting(eq(WAITLIST_ID), eq(USER_ID), any(LocalDateTime.class)))
                .thenReturn(0);

        assertThatThrownBy(() -> waitlistService.cancelWaitlist(WAITLIST_ID, USER_ID))
                .isInstanceOf(BusinessException.class)
                .hasMessage(ErrorCode.WAITLIST_STATUS_INVALID.getMessage());
    }

    @Test
    @DisplayName("管理员取消候补：不要求本人 userId，但仍使用 WAITING 条件更新")
    void adminCancelUsesConditionalUpdateWithoutOwner() {
        when(waitlistMapper.selectById(WAITLIST_ID)).thenReturn(waitlist(USER_ID, "WAITING"));
        when(waitlistMapper.cancelWaiting(eq(WAITLIST_ID), isNull(), any(LocalDateTime.class)))
                .thenReturn(1);

        waitlistService.cancelWaitlistForAdmin(WAITLIST_ID);

        verify(waitlistMapper).cancelWaiting(eq(WAITLIST_ID), isNull(), any(LocalDateTime.class));
        verify(waitlistMapper, never()).updateById(any(Waitlist.class));
    }

    @Test
    @DisplayName("管理员取消候补：已递补记录仍返回 409 业务冲突")
    void adminCancelPromotedIsRejected() {
        when(waitlistMapper.selectById(WAITLIST_ID)).thenReturn(waitlist(USER_ID, "PROMOTED"));

        assertThatThrownBy(() -> waitlistService.cancelWaitlistForAdmin(WAITLIST_ID))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getCode())
                .isEqualTo(ErrorCode.WAITLIST_STATUS_INVALID);

        verify(waitlistMapper, never()).cancelWaiting(anyLong(), any(), any(LocalDateTime.class));
    }

    // ── 递补 ────────────────────────────────────────────────────

    @Test
    @DisplayName("递补成功：条件更新为 PROMOTED 并清空 active_key")
    void promoteUsesConditionalUpdate() {
        ResourceSlot slot = futureSlot();
        Waitlist waiting = waitlist(USER_ID, "WAITING");
        when(resourceSlotMapper.selectByIdForUpdate(SLOT_ID)).thenReturn(slot);
        when(waitlistMapper.selectFirstWaitingBySlotId(SLOT_ID)).thenReturn(waiting);
        when(userMapper.selectById(USER_ID)).thenReturn(enabledUser());
        when(reservationMapper.selectCount(any())).thenReturn(0L);
        when(reservationTxService.createFromWaitlist(waiting)).thenReturn(new Reservation());
        when(waitlistMapper.markPromoted(eq(WAITLIST_ID), any(LocalDateTime.class))).thenReturn(1);

        assertThat(waitlistService.promoteNext(SLOT_ID)).isTrue();

        verify(waitlistMapper).markPromoted(eq(WAITLIST_ID), any(LocalDateTime.class));
        verify(waitlistMapper, never()).updateById(any(Waitlist.class));
    }

    @Test
    @DisplayName("递补中断：资源或时段不可用时终止递补，不把队列用户批量标为 EXPIRED")
    void promoteStopsWithoutSkippingWhenSlotUnavailable() {
        ResourceSlot slot = futureSlot();
        Waitlist waiting = waitlist(USER_ID, "WAITING");
        when(resourceSlotMapper.selectByIdForUpdate(SLOT_ID)).thenReturn(slot);
        when(waitlistMapper.selectFirstWaitingBySlotId(SLOT_ID)).thenReturn(waiting);
        when(userMapper.selectById(USER_ID)).thenReturn(enabledUser());
        when(reservationMapper.selectCount(any())).thenReturn(0L);
        when(reservationTxService.createFromWaitlist(waiting))
                .thenThrow(new BusinessException(ErrorCode.RESERVATION_SLOT_FULL));

        assertThat(waitlistService.promoteNext(SLOT_ID)).isFalse();

        verify(waitlistMapper, never()).markSkipped(anyLong(), any(), any(LocalDateTime.class));
    }

    // ── 过期清理 ────────────────────────────────────────────────

    @Test
    @DisplayName("过期清理：先分批查询过期 ID，再批量 UPDATE 并清空 active_key")
    void expireWaitlistsUsesBulkUpdate() {
        when(waitlistMapper.selectExpiredWaitingIds(any(LocalDate.class), any(LocalTime.class), eq(200)))
                .thenReturn(List.of(1L, 2L, 3L));
        when(waitlistMapper.expireByIds(anyList(), any(LocalDateTime.class))).thenReturn(3);

        assertThat(waitlistService.expireWaitlists()).isEqualTo(3);

        verify(waitlistMapper).selectExpiredWaitingIds(any(LocalDate.class), any(LocalTime.class), eq(200));
        verify(waitlistMapper).expireByIds(anyList(), any(LocalDateTime.class));
        verify(waitlistMapper, never()).updateById(any(Waitlist.class));
    }

    @Test
    @DisplayName("管理员查询候补：研修室名称筛选会传递并转义 LIKE 通配符")
    void getWaitlistsForAdminFiltersByResourceName() {
        WaitlistAdminQueryDTO query = new WaitlistAdminQueryDTO();
        query.setResourceName(" A%_101 ");
        Page<WaitListDetailVO> resultPage = new Page<>(1, 10);
        when(waitlistMapper.getWaitList(any(), isNull(), isNull(), eq("A!%!_101"),
                isNull(), isNull(), isNull())).thenReturn(resultPage);

        waitlistService.getWaitlistsForAdmin(query);

        verify(waitlistMapper).getWaitList(any(), isNull(), isNull(), eq("A!%!_101"),
                isNull(), isNull(), isNull());
    }

    // ── 测试数据 ────────────────────────────────────────────────

    private Waitlist waitlist(Long userId, String status) {
        Waitlist waitlist = new Waitlist();
        waitlist.setWaitlistId(WAITLIST_ID);
        waitlist.setUserId(userId);
        waitlist.setSlotId(SLOT_ID);
        waitlist.setResourceId(1001L);
        waitlist.setRequestId("req-" + WAITLIST_ID);
        waitlist.setActiveKey(userId + ":" + SLOT_ID);
        waitlist.setQueueNo(1);
        waitlist.setStatus(WaitlistStatus.valueOf(status));
        return waitlist;
    }

    private ResourceSlot futureSlot() {
        ResourceSlot slot = new ResourceSlot();
        slot.setSlotId(SLOT_ID);
        slot.setResourceId(1001L);
        slot.setSlotDate(LocalDate.now().plusDays(1));
        slot.setStartTime(LocalTime.of(9, 0));
        slot.setEndTime(LocalTime.of(10, 0));
        slot.setBookingCapacity(1);
        slot.setReservedCount(0);
        slot.setStatus(ResourceSlotStatus.FULL);
        return slot;
    }

    private User enabledUser() {
        User user = new User();
        user.setUserId(USER_ID);
        user.setUsername("waitlist-user");
        user.setStatus(com.github.acer20246.resourceflow.common.enums.Status.ENABLED);
        return user;
    }

    @Test
    @DisplayName("管理员查询候补：按学号过滤，不限定 userId，并转换日期区间")
    void getWaitlistsForAdminFiltersByStudentNumber() {
        LocalDate startDate = LocalDate.of(2026, 11, 1);
        LocalDate endDate = LocalDate.of(2026, 11, 30);
        WaitlistAdminQueryDTO query = new WaitlistAdminQueryDTO();
        query.setStatus(WaitlistStatus.WAITING);
        query.setStudentNumber(" 2023010101 ");
        query.setStartDate(startDate);
        query.setEndDate(endDate);
        query.setPage(1);
        query.setPageSize(10);

        Page<WaitListDetailVO> resultPage = new Page<>(1, 10);
        resultPage.setRecords(List.of(WaitListDetailVO.builder()
                .waitlistId(WAITLIST_ID)
                .studentNumber("2023010101")
                .status(WaitlistStatus.WAITING)
                .build()));
        resultPage.setTotal(1);
        when(waitlistMapper.getWaitList(any(), isNull(), eq(WaitlistStatus.WAITING),
                isNull(), eq("2023010101"), eq(startDate.atStartOfDay()), eq(endDate.plusDays(1).atStartOfDay())))
                .thenReturn(resultPage);

        PageResult<WaitListDetailVO> result = waitlistService.getWaitlistsForAdmin(query);

        assertThat(result.total()).isEqualTo(1);
        assertThat(result.records()).hasSize(1);
        assertThat(result.records().get(0).getStudentNumber()).isEqualTo("2023010101");
        verify(waitlistMapper).getWaitList(any(), isNull(), eq(WaitlistStatus.WAITING),
                isNull(), eq("2023010101"), eq(startDate.atStartOfDay()), eq(endDate.plusDays(1).atStartOfDay()));
    }
}
