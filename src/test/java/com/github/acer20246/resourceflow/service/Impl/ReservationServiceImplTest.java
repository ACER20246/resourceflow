package com.github.acer20246.resourceflow.service.Impl;

import com.github.acer20246.resourceflow.common.enums.ErrorCode;
import com.github.acer20246.resourceflow.common.enums.ReservationStatus;
import com.github.acer20246.resourceflow.common.enums.ResourceSlotStatus;
import com.github.acer20246.resourceflow.common.exception.BusinessException;
import com.github.acer20246.resourceflow.common.result.PageResult;
import com.github.acer20246.resourceflow.dto.ReservationAdminQueryDTO;
import com.github.acer20246.resourceflow.dto.ReservationDTO;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.acer20246.resourceflow.entity.Reservation;
import com.github.acer20246.resourceflow.entity.ResourceSlot;
import com.github.acer20246.resourceflow.mapper.ReservationMapper;
import com.github.acer20246.resourceflow.mapper.ResourceSlotMapper;
import com.github.acer20246.resourceflow.service.ReservationGuard;
import com.github.acer20246.resourceflow.service.ReservationTxService;
import com.github.acer20246.resourceflow.service.WaitlistService;
import com.github.acer20246.resourceflow.vo.ReservationVO;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * {@link ReservationServiceImpl} 单元测试。
 *
 * <p>覆盖两层职责：外层编排（幂等占位 → 时段占位 → 事务写入 → 回写 / 补偿）与
 * 状态机相关操作（取消、状态流转、签到、定时任务）。事务内部的字段级校验由
 * {@code ReservationTxService} 与并发测试覆盖。</p>
 */
@ExtendWith(MockitoExtension.class)
class ReservationServiceImplTest {

    private static final Long USER_ID = 10001L;
    private static final Long OTHER_USER_ID = 10002L;
    private static final Long RESOURCE_ID = 1001L;
    private static final Long SLOT_ID = 90001L;
    private static final Long RESERVATION_ID = 50001L;

    @Mock
    private ReservationMapper reservationMapper;

    @Mock
    private ResourceSlotMapper resourceSlotMapper;

    @Mock
    private ReservationTxService reservationTxService;

    @Mock
    private ReservationGuard guard;

    @Mock
    private WaitlistService waitlistService;

    @Mock
    private TransactionTemplate transactionTemplate;

    @InjectMocks
    private ReservationServiceImpl reservationService;



    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(reservationService, "checkInGraceMinutes", 15L);
        TransactionSynchronizationManager.initSynchronization();
        lenient().when(transactionTemplate.execute(any())).thenAnswer(inv -> {
            TransactionCallback<?> callback = inv.getArgument(0);
            return callback.doInTransaction(null);
        });
    }

    @AfterEach
    void tearDown() {
        TransactionSynchronizationManager.clearSynchronization();
    }

    // ── 创建预约：外层编排 ────────────────────────────────────────

    @Test
    @DisplayName("创建预约：幂等键已是 DONE，直接返回原预约且不再抢占")
    void createWhenIdempotentDone() {
        Reservation existing = buildReservation("CONFIRMED");
        ReservationVO vo = ReservationVO.builder().reservationId(RESERVATION_ID).build();
        when(reservationTxService.loadBookableSlot(RESOURCE_ID, SLOT_ID)).thenReturn(buildSlot());
        when(guard.tryAcquire(anyString(), anyString()))
                .thenReturn(new ReservationGuard.IdemOutcome(ReservationGuard.IdemState.DONE, RESERVATION_ID));
        when(reservationMapper.selectById(RESERVATION_ID)).thenReturn(existing);
        when(reservationTxService.toVOForRequest(existing, RESOURCE_ID, SLOT_ID)).thenReturn(vo);

        ReservationVO result = reservationService.createReservation(USER_ID, buildDTO());

        assertThat(result.getReservationId()).isEqualTo(RESERVATION_ID);
        verify(guard, never()).tryClaim(anyString(), anyString());
        verify(reservationTxService, never()).create(anyLong(), any());
    }

    @Test
    @DisplayName("创建预约：数据库已有结果时不再校验当前时段状态")
    void createWhenPersistentIdemExistsSkipsBookableValidation() {
        Reservation existing = buildReservation("CONFIRMED");
        ReservationVO vo = ReservationVO.builder().reservationId(RESERVATION_ID).build();
        when(reservationTxService.findByRequestId(USER_ID, "req-0001")).thenReturn(existing);
        when(reservationTxService.toVOForRequest(existing, RESOURCE_ID, SLOT_ID)).thenReturn(vo);

        ReservationVO result = reservationService.createReservation(USER_ID, buildDTO());

        assertThat(result.getReservationId()).isEqualTo(RESERVATION_ID);
        verify(reservationTxService, never()).loadBookableSlot(anyLong(), anyLong());
        verify(guard, never()).tryAcquire(anyString(), anyString());
        verify(reservationTxService, never()).create(anyLong(), any());
    }

    @Test
    @DisplayName("创建预约：相同 requestId 用于其他时段时返回幂等冲突")
    void createWhenIdempotentRequestPayloadDiffers() {
        Reservation existing = buildReservation("CONFIRMED");
        when(reservationTxService.findByRequestId(USER_ID, "req-0001")).thenReturn(existing);
        when(reservationTxService.toVOForRequest(existing, RESOURCE_ID, SLOT_ID + 1))
                .thenThrow(new BusinessException(ErrorCode.RESERVATION_REQUEST_CONFLICT));
        ReservationDTO otherSlotRequest = buildDTO();
        otherSlotRequest.setSlotId(SLOT_ID + 1);

        assertThatThrownBy(() -> reservationService.createReservation(USER_ID, otherSlotRequest))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getCode())
                .isEqualTo(ErrorCode.RESERVATION_REQUEST_CONFLICT);

        verify(reservationTxService, never()).loadBookableSlot(anyLong(), anyLong());
        verify(guard, never()).tryAcquire(anyString(), anyString());
    }

    @Test
    @DisplayName("创建预约：同一请求正在处理中，提示稍后重试")
    void createWhenIdempotentInProgress() {
        when(reservationTxService.loadBookableSlot(RESOURCE_ID, SLOT_ID)).thenReturn(buildSlot());
        when(guard.tryAcquire(anyString(), anyString()))
                .thenReturn(new ReservationGuard.IdemOutcome(ReservationGuard.IdemState.IN_PROGRESS, null));

        assertThatThrownBy(() -> reservationService.createReservation(USER_ID, buildDTO()))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("正在处理中");

        verify(guard, never()).tryClaim(anyString(), anyString());
        verify(reservationTxService, never()).create(anyLong(), any());
    }

    @Test
    @DisplayName("创建预约：抢占 BUSY 只表示处理中，不误报为已约满")
    void createWhenSlotClaimIsBusy() {
        when(reservationTxService.loadBookableSlot(RESOURCE_ID, SLOT_ID)).thenReturn(buildSlot());
        when(guard.tryAcquire(anyString(), anyString()))
                .thenReturn(new ReservationGuard.IdemOutcome(ReservationGuard.IdemState.ACQUIRED, null));
        when(guard.tryClaim(anyString(), anyString())).thenReturn(ReservationGuard.ClaimResult.BUSY);

        assertThatThrownBy(() -> reservationService.createReservation(USER_ID, buildDTO()))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("正在处理中")
                .extracting(e -> ((BusinessException) e).getCode())
                .isEqualTo(ErrorCode.RESERVATION_REQUEST_IN_PROGRESS);

        verify(guard).clear(anyString(), anyString());
        verify(reservationTxService, never()).create(anyLong(), any());
    }

    @Test
    @DisplayName("创建预约：成功后回写幂等和已满标记，并释放短期抢占锁")
    void createSuccess() {
        ReservationVO created = ReservationVO.builder()
                .reservationId(RESERVATION_ID).status(ReservationStatus.CONFIRMED).build();
        when(reservationTxService.loadBookableSlot(RESOURCE_ID, SLOT_ID)).thenReturn(buildSlot());
        when(guard.tryAcquire(anyString(), anyString()))
                .thenReturn(new ReservationGuard.IdemOutcome(ReservationGuard.IdemState.ACQUIRED, null));
        when(guard.tryClaim(anyString(), anyString())).thenReturn(ReservationGuard.ClaimResult.ACQUIRED);
        when(reservationTxService.create(eq(USER_ID), any(ReservationDTO.class))).thenReturn(created);

        ReservationVO result = reservationService.createReservation(USER_ID, buildDTO());

        assertThat(result).isSameAs(created);
        verify(guard).tryClaim(anyString(), anyString());
        verify(guard).markDone(anyString(), eq(RESERVATION_ID));
        verify(guard).markSlotFull(anyString());
        verify(guard).releaseClaim(anyString(), anyString());
    }

    @Test
    @DisplayName("创建预约：事务抛异常时释放抢占锁并清理幂等键，异常继续上抛")
    void createWhenTxFailsCompensates() {
        when(reservationTxService.loadBookableSlot(RESOURCE_ID, SLOT_ID)).thenReturn(buildSlot());
        when(guard.tryAcquire(anyString(), anyString()))
                .thenReturn(new ReservationGuard.IdemOutcome(ReservationGuard.IdemState.ACQUIRED, null));
        when(guard.tryClaim(anyString(), anyString())).thenReturn(ReservationGuard.ClaimResult.ACQUIRED);
        when(reservationTxService.create(eq(USER_ID), any(ReservationDTO.class)))
                .thenThrow(new BusinessException("该时段已约满，可加入候补"));

        assertThatThrownBy(() -> reservationService.createReservation(USER_ID, buildDTO()))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("已约满");

        verify(guard).releaseClaim(anyString(), anyString());
        verify(guard).clear(anyString(), anyString());
        verify(guard, never()).markDone(anyString(), any());
    }

    @Test
    @DisplayName("创建预约：Redis 降级时跳过闸门，继续走数据库")
    void createWhenRedisDegraded() {
        ReservationVO created = ReservationVO.builder()
                .reservationId(RESERVATION_ID).status(ReservationStatus.CONFIRMED).build();
        when(reservationTxService.loadBookableSlot(RESOURCE_ID, SLOT_ID)).thenReturn(buildSlot());
        when(guard.tryAcquire(anyString(), anyString()))
                .thenReturn(new ReservationGuard.IdemOutcome(ReservationGuard.IdemState.DEGRADED, null));
        when(guard.tryClaim(anyString(), anyString())).thenReturn(ReservationGuard.ClaimResult.DEGRADED);
        when(reservationTxService.create(eq(USER_ID), any(ReservationDTO.class))).thenReturn(created);

        ReservationVO result = reservationService.createReservation(USER_ID, buildDTO());

        assertThat(result.getReservationId()).isEqualTo(RESERVATION_ID);
        verify(guard, never()).releaseClaim(anyString(), anyString());
    }

    @Test
    @DisplayName("创建预约：已满缓存残留时回源数据库，清除陈旧键后继续预约")
    void createWhenFullCacheIsStale() {
        ReservationVO created = ReservationVO.builder()
                .reservationId(RESERVATION_ID).status(ReservationStatus.CONFIRMED).build();
        when(guard.isSlotFull(anyString())).thenReturn(true);
        when(reservationTxService.loadBookableSlot(RESOURCE_ID, SLOT_ID)).thenReturn(buildSlot());
        when(guard.tryAcquire(anyString(), anyString()))
                .thenReturn(new ReservationGuard.IdemOutcome(ReservationGuard.IdemState.ACQUIRED, null));
        when(guard.tryClaim(anyString(), anyString())).thenReturn(ReservationGuard.ClaimResult.ACQUIRED);
        when(reservationTxService.create(eq(USER_ID), any(ReservationDTO.class))).thenReturn(created);

        ReservationVO result = reservationService.createReservation(USER_ID, buildDTO());

        assertThat(result).isSameAs(created);
        verify(guard).evictSlotFull(anyString());
        verify(reservationTxService).create(eq(USER_ID), any(ReservationDTO.class));
    }

    @Test
    @DisplayName("创建预约：数据库确认时段仍满时必须拒绝")
    void createWhenFullCacheIsConfirmedByDatabase() {
        ResourceSlot fullSlot = buildSlot();
        fullSlot.setReservedCount(1);
        fullSlot.setStatus(ResourceSlotStatus.FULL);
        when(guard.isSlotFull(anyString())).thenReturn(true);
        when(reservationTxService.loadBookableSlot(RESOURCE_ID, SLOT_ID)).thenReturn(fullSlot);

        assertThatThrownBy(() -> reservationService.createReservation(USER_ID, buildDTO()))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getCode())
                .isEqualTo(ErrorCode.RESERVATION_SLOT_FULL);

        verify(guard).markSlotFull(anyString());
        verify(guard, never()).evictSlotFull(anyString());
        verify(guard, never()).tryAcquire(anyString(), anyString());
        verify(reservationTxService, never()).create(anyLong(), any());
    }

    // ── 取消预约 ─────────────────────────────────────────────────

    @Test
    @DisplayName("取消预约：CONFIRMED 流转为 CANCELLED 并回补名额")
    void cancelConfirmedReleasesCapacity() {
        Reservation confirmed = buildReservation("CONFIRMED");
        Reservation cancelled = buildReservation("CANCELLED");
        ReservationVO cancelledVO = ReservationVO.builder().reservationId(RESERVATION_ID).status(ReservationStatus.CANCELLED).build();
        when(reservationMapper.selectById(RESERVATION_ID)).thenReturn(confirmed, cancelled);
        when(reservationMapper.transit(eq(RESERVATION_ID), eq("CONFIRMED"), eq("CANCELLED"), any(LocalDateTime.class)))
                .thenReturn(1);
        when(resourceSlotMapper.selectById(SLOT_ID)).thenReturn(buildSlot());
        when(reservationTxService.toVO(cancelled)).thenReturn(cancelledVO);
        when(resourceSlotMapper.release(SLOT_ID)).thenReturn(1);
        when(waitlistService.promoteNext(SLOT_ID)).thenReturn(false);
        ReservationVO result = reservationService.cancelReservation(RESERVATION_ID, USER_ID, false);

        assertThat(result.getStatus()).isEqualTo(ReservationStatus.CANCELLED);
        verify(resourceSlotMapper).release(SLOT_ID);
        verify(waitlistService).promoteNext(SLOT_ID);
    }

    @Test
    @DisplayName("取消预约：COMPLETED 是终态，不允许再取消")
    void cancelCompletedIsRejected() {
        when(reservationMapper.selectById(RESERVATION_ID)).thenReturn(buildReservation("COMPLETED"));

        assertThatThrownBy(() -> reservationService.cancelReservation(RESERVATION_ID, USER_ID, false))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("不允许从 COMPLETED 流转到 CANCELLED");

        verify(reservationMapper, never()).transit(any(), any(), any(), any());
        verify(resourceSlotMapper, never()).release(anyLong());
    }

    @Test
    @DisplayName("取消预约：不能操作他人的预约")
    void cancelOthersReservationIsRejected() {
        when(reservationMapper.selectById(RESERVATION_ID)).thenReturn(buildReservation("CONFIRMED"));

        assertThatThrownBy(() -> reservationService.cancelReservation(RESERVATION_ID, OTHER_USER_ID, false))
                .isInstanceOf(BusinessException.class)
                .hasMessage("无权操作他人的预约");

        verify(reservationMapper, never()).transit(any(), any(), any(), any());
    }

    @Test
    @DisplayName("取消预约：已签到的预约不允许取消")
    void cancelCheckedInReservationIsRejected() {
        Reservation checkedIn = buildReservation("CONFIRMED");
        checkedIn.setCheckedInAt(LocalDateTime.now().minusMinutes(5));
        when(reservationMapper.selectById(RESERVATION_ID)).thenReturn(checkedIn);

        assertThatThrownBy(() -> reservationService.cancelReservation(RESERVATION_ID, USER_ID, false))
                .isInstanceOf(BusinessException.class)
                .hasMessage("预约已签到，无法取消")
                .extracting(e -> ((BusinessException) e).getCode())
                .isEqualTo(ErrorCode.RESERVATION_STATUS_INVALID);

        verify(reservationMapper, never()).transit(any(), any(), any(), any());
        verify(resourceSlotMapper, never()).release(anyLong());
    }

    @Test
    @DisplayName("取消预约：已开始的预约不允许取消")
    void cancelStartedReservationIsRejected() {
        when(reservationMapper.selectById(RESERVATION_ID)).thenReturn(buildReservation("CONFIRMED"));
        when(resourceSlotMapper.selectById(SLOT_ID)).thenReturn(buildSlot(LocalDateTime.now().minusMinutes(1)));

        assertThatThrownBy(() -> reservationService.cancelReservation(RESERVATION_ID, USER_ID, false))
                .isInstanceOf(BusinessException.class)
                .hasMessage("预约已开始，无法取消")
                .extracting(e -> ((BusinessException) e).getCode())
                .isEqualTo(ErrorCode.RESERVATION_STATUS_INVALID);

        verify(reservationMapper, never()).transit(any(), any(), any(), any());
        verify(resourceSlotMapper, never()).release(anyLong());
    }

    // ── 状态流转 ─────────────────────────────────────────────────

    @Test
    @DisplayName("状态流转：流转为 CANCELLED 时复用取消校验，拦截已签到预约")
    void changeStatusToCancelledRejectsCheckedIn() {
        Reservation checkedIn = buildReservation("CONFIRMED");
        checkedIn.setCheckedInAt(LocalDateTime.now().minusMinutes(5));
        when(reservationMapper.selectById(RESERVATION_ID)).thenReturn(checkedIn);

        assertThatThrownBy(() -> reservationService.changeStatus(RESERVATION_ID, ReservationStatus.CANCELLED, USER_ID, true))
                .isInstanceOf(BusinessException.class)
                .hasMessage("预约已签到，无法取消")
                .extracting(e -> ((BusinessException) e).getCode())
                .isEqualTo(ErrorCode.RESERVATION_STATUS_INVALID);

        verify(reservationMapper, never()).transit(any(), any(), any(), any());
    }

    @Test
    @DisplayName("状态流转：流转为 COMPLETED 时复用完成校验，拦截未开始预约")
    void changeStatusToCompletedRejectsBeforeStart() {
        when(reservationMapper.selectById(RESERVATION_ID)).thenReturn(buildReservation("CONFIRMED"));
        when(resourceSlotMapper.selectById(SLOT_ID)).thenReturn(buildSlot(LocalDateTime.now().plusHours(1)));

        assertThatThrownBy(() -> reservationService.changeStatus(RESERVATION_ID, ReservationStatus.COMPLETED, USER_ID, true))
                .isInstanceOf(BusinessException.class)
                .hasMessage("预约尚未开始，无法完成")
                .extracting(e -> ((BusinessException) e).getCode())
                .isEqualTo(ErrorCode.RESERVATION_STATUS_INVALID);

        verify(reservationMapper, never()).transit(any(), any(), any(), any());
    }

    @Test
    @DisplayName("状态流转：CANCELLED 是终态，不能再流转")
    void changeStatusWithIllegalTransition() {
        when(reservationMapper.selectById(RESERVATION_ID)).thenReturn(buildReservation("CANCELLED"));

        assertThatThrownBy(() -> reservationService.changeStatus(RESERVATION_ID, ReservationStatus.CONFIRMED, USER_ID, false))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("不允许从 CANCELLED 流转到 CONFIRMED");

        verify(reservationMapper, never()).transit(any(), any(), any(), any());
    }

    @Test
    @DisplayName("状态流转：条件更新影响 0 行时提示刷新重试")
    void changeStatusWhenConcurrentlyModified() {
        when(reservationMapper.selectById(RESERVATION_ID)).thenReturn(buildReservation("CONFIRMED"));
        when(resourceSlotMapper.selectById(SLOT_ID)).thenReturn(buildSlot());
        when(reservationMapper.transit(eq(RESERVATION_ID), eq("CONFIRMED"), eq("CANCELLED"), any(LocalDateTime.class)))
                .thenReturn(0);

        assertThatThrownBy(() -> reservationService.cancelReservation(RESERVATION_ID, USER_ID, true))
                .isInstanceOf(BusinessException.class)
                .hasMessage("预约状态已被并发修改，请刷新后重试");
    }

    // ── 签到 ─────────────────────────────────────────────────────

    @Test
    @DisplayName("签到：时段开始 5 分钟内可签到")
    void checkInSuccess() {
        LocalDateTime start = LocalDateTime.now().minusMinutes(5);
        when(reservationMapper.selectById(RESERVATION_ID)).thenReturn(buildReservation("CONFIRMED"));
        when(resourceSlotMapper.selectById(SLOT_ID)).thenReturn(buildSlot(start));
        when(reservationMapper.checkInReservation(RESERVATION_ID)).thenReturn(1);

        assertThat(reservationService.checkInReservation(RESERVATION_ID, USER_ID, false)).isTrue();
    }

    @Test
    @DisplayName("签到：时段尚未开始，拒绝")
    void checkInBeforeStart() {
        LocalDateTime start = LocalDateTime.now().plusHours(1);
        when(reservationMapper.selectById(RESERVATION_ID)).thenReturn(buildReservation("CONFIRMED"));
        when(resourceSlotMapper.selectById(SLOT_ID)).thenReturn(buildSlot(start));

        assertThatThrownBy(() -> reservationService.checkInReservation(RESERVATION_ID, USER_ID, false))
                .isInstanceOf(BusinessException.class)
                .hasMessage("预约尚未开始，无法签到");

        verify(reservationMapper, never()).checkInReservation(anyLong());
    }

    @Test
    @DisplayName("签到：超过 15 分钟宽限期，拒绝")
    void checkInAfterGracePeriod() {
        LocalDateTime start = LocalDateTime.now().minusMinutes(30);
        when(reservationMapper.selectById(RESERVATION_ID)).thenReturn(buildReservation("CONFIRMED"));
        when(resourceSlotMapper.selectById(SLOT_ID)).thenReturn(buildSlot(start));

        assertThatThrownBy(() -> reservationService.checkInReservation(RESERVATION_ID, USER_ID, false))
                .isInstanceOf(BusinessException.class)
                .hasMessage("签到已过宽限期，无法签到");
    }

    @Test
    @DisplayName("签到：只有 CONFIRMED 状态可以签到")
    void checkInRequiresConfirmedStatus() {
        when(reservationMapper.selectById(RESERVATION_ID)).thenReturn(buildReservation("CANCELLED"));

        assertThatThrownBy(() -> reservationService.checkInReservation(RESERVATION_ID, USER_ID, false))
                .isInstanceOf(BusinessException.class);

        verify(resourceSlotMapper, never()).selectById(anyLong());
    }

    // ── 定时任务 ─────────────────────────────────────────────────

    @Test
    @DisplayName("定时任务：已结束的 CONFIRMED 置为 COMPLETED，且不回补名额")
    void completeFinishedReservations() {
        Reservation finished = buildReservation("CONFIRMED");
        when(reservationMapper.selectFinishedConfirmed(
                any(LocalDate.class), any(LocalTime.class), eq(200)))
                .thenReturn(List.of(finished));
        when(reservationMapper.transit(eq(RESERVATION_ID), eq("CONFIRMED"), eq("COMPLETED"), any(LocalDateTime.class)))
                .thenReturn(1);

        assertThat(reservationService.completeFinishedReservations()).isEqualTo(1);

        // COMPLETED 不回补名额：时段已经结束
        verify(resourceSlotMapper, never()).release(anyLong());
    }

    @Test
    @DisplayName("定时任务：未签到过期回补计数且不递补")
    void expireUnCheckedInReservations() {
        Reservation expired = buildReservation("CONFIRMED");
        when(reservationMapper.selectExpiredCheckIn(
                any(LocalDate.class), any(LocalTime.class), eq(200)))
                .thenReturn(List.of(expired));
        when(reservationMapper.expireUncheckedIn(
                any(LocalDate.class), any(LocalTime.class), eq(RESERVATION_ID), any(LocalDateTime.class)))
                .thenReturn(1);
        when(resourceSlotMapper.releaseExpired(SLOT_ID)).thenReturn(1);

        assertThat(reservationService.expireUnCheckedInReservations()).isEqualTo(1);

        verify(resourceSlotMapper).releaseExpired(SLOT_ID);
        verify(resourceSlotMapper, never()).release(anyLong());
        verify(waitlistService, never()).promoteNext(anyLong());
    }

    @Test
    @DisplayName("定时任务：状态已被并发修改时不计数")
    void expireUnCheckedInReservationsSkipsConcurrentModified() {
        Reservation expired = buildReservation("CONFIRMED");
        when(reservationMapper.selectExpiredCheckIn(
                any(LocalDate.class), any(LocalTime.class), eq(200)))
                .thenReturn(List.of(expired));
        when(reservationMapper.expireUncheckedIn(
                any(LocalDate.class), any(LocalTime.class), eq(RESERVATION_ID), any(LocalDateTime.class)))
                .thenReturn(0);

        assertThat(reservationService.expireUnCheckedInReservations()).isZero();
        verify(resourceSlotMapper, never()).release(anyLong());
        verify(resourceSlotMapper, never()).releaseExpired(anyLong());
        verify(waitlistService, never()).promoteNext(anyLong());
    }

    // ── 查询权限 ─────────────────────────────────────────────────

    @Test
    @DisplayName("查询详情：本人可以查看")
    void getReservationByIdByOwner() {
        Reservation reservation = buildReservation("CONFIRMED");
        when(reservationMapper.selectById(RESERVATION_ID)).thenReturn(reservation);
        when(reservationTxService.toVO(reservation)).thenReturn(
                ReservationVO.builder().reservationId(RESERVATION_ID).userId(USER_ID).resourceName("A101 研修室").build());

        ReservationVO result = reservationService.getReservationById(RESERVATION_ID, USER_ID, false);

        assertThat(result.getUserId()).isEqualTo(USER_ID);
        assertThat(result.getResourceName()).isEqualTo("A101 研修室");
    }

    @Test
    @DisplayName("查询详情：普通用户不能查看他人的预约")
    void getReservationByIdByOtherUserIsRejected() {
        when(reservationMapper.selectById(RESERVATION_ID)).thenReturn(buildReservation("CONFIRMED"));

        assertThatThrownBy(() -> reservationService.getReservationById(RESERVATION_ID, OTHER_USER_ID, false))
                .isInstanceOf(BusinessException.class);
    }

    // ── 测试数据 ─────────────────────────────────────────────────

    private ResourceSlot buildSlot() {
        return buildSlot(LocalDateTime.now().plusDays(1).withHour(9).withMinute(0).withSecond(0).withNano(0));
    }

    private ResourceSlot buildSlot(LocalDateTime start) {
        ResourceSlot slot = new ResourceSlot();
        slot.setSlotId(SLOT_ID);
        slot.setResourceId(RESOURCE_ID);
        slot.setSlotDate(start.toLocalDate());
        slot.setStartTime(start.toLocalTime());
        slot.setEndTime(start.plusHours(1).toLocalTime());
        slot.setBookingCapacity(1);
        slot.setReservedCount(0);
        slot.setStatus(ResourceSlotStatus.AVAILABLE);
        return slot;
    }

    private ReservationDTO buildDTO() {
        return ReservationDTO.builder()
                .resourceId(RESOURCE_ID)
                .slotId(SLOT_ID)
                .requestId("req-0001")
                .remark("项目讨论")
                .build();
    }

    private Reservation buildReservation(String status) {
        Reservation reservation = new Reservation();
        reservation.setReservationId(RESERVATION_ID);
        reservation.setUserId(USER_ID);
        reservation.setSlotId(SLOT_ID);
        reservation.setRequestId("req-0001");
        reservation.setActiveKey(String.valueOf(SLOT_ID));
        reservation.setStatus(ReservationStatus.valueOf(status));
        return reservation;
    }

    @Test
    @DisplayName("管理员查询预约：按学号过滤，不限定 userId，并转换日期区间")
    void getReservationsForAdminFiltersByStudentNumber() {
        LocalDate startDate = LocalDate.of(2026, 11, 1);
        LocalDate endDate = LocalDate.of(2026, 11, 30);
        ReservationAdminQueryDTO query = new ReservationAdminQueryDTO();
        query.setStatus(ReservationStatus.CONFIRMED);
        query.setStudentNumber(" 2023010101 ");
        query.setStartDate(startDate);
        query.setEndDate(endDate);
        query.setPage(2);
        query.setPageSize(20);

        Page<ReservationVO> resultPage = new Page<>(2, 20);
        resultPage.setRecords(List.of(ReservationVO.builder()
                .reservationId(RESERVATION_ID)
                .studentNumber("2023010101")
                .status(ReservationStatus.CONFIRMED)
                .build()));
        resultPage.setTotal(1);
        when(reservationMapper.getReservation(any(), isNull(), eq(ReservationStatus.CONFIRMED),
                isNull(), eq("2023010101"), eq(startDate.atStartOfDay()), eq(endDate.plusDays(1).atStartOfDay())))
                .thenReturn(resultPage);

        PageResult<ReservationVO> result = reservationService.getReservationsForAdmin(query);

        assertThat(result.total()).isEqualTo(1);
        assertThat(result.records()).hasSize(1);
        assertThat(result.records().get(0).getStudentNumber()).isEqualTo("2023010101");
        verify(reservationMapper).getReservation(any(), isNull(), eq(ReservationStatus.CONFIRMED),
                isNull(), eq("2023010101"), eq(startDate.atStartOfDay()), eq(endDate.plusDays(1).atStartOfDay()));
    }

    @Test
    @DisplayName("管理员查询预约：研修室名称筛选会传递并转义 LIKE 通配符")
    void getReservationsForAdminFiltersByResourceName() {
        ReservationAdminQueryDTO query = new ReservationAdminQueryDTO();
        query.setResourceName(" A%_101 ");
        Page<ReservationVO> resultPage = new Page<>(1, 10);
        when(reservationMapper.getReservation(any(), isNull(), isNull(), eq("A!%!_101"),
                isNull(), isNull(), isNull())).thenReturn(resultPage);

        reservationService.getReservationsForAdmin(query);

        verify(reservationMapper).getReservation(any(), isNull(), isNull(), eq("A!%!_101"),
                isNull(), isNull(), isNull());
    }

    @Test
    @DisplayName("管理员查询预约：开始日期晚于结束日期时抛出参数异常")
    void getReservationsForAdminRejectsInvalidDateRange() {
        ReservationAdminQueryDTO query = new ReservationAdminQueryDTO();
        query.setStartDate(LocalDate.of(2026, 12, 2));
        query.setEndDate(LocalDate.of(2026, 12, 1));

        assertThatThrownBy(() -> reservationService.getReservationsForAdmin(query))
                .isInstanceOf(BusinessException.class)
                .hasMessage("开始日期不能晚于结束日期");
        verify(reservationMapper, never()).getReservation(any(), any(), any(), any(), any(), any(), any());
    }
}
