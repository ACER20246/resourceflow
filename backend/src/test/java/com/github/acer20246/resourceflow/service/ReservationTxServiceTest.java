package com.github.acer20246.resourceflow.service;

import com.github.acer20246.resourceflow.common.enums.ErrorCode;
import com.github.acer20246.resourceflow.common.enums.ReservationStatus;
import com.github.acer20246.resourceflow.common.enums.ResourceSlotStatus;
import com.github.acer20246.resourceflow.common.enums.Status;
import com.github.acer20246.resourceflow.common.exception.BusinessException;
import com.github.acer20246.resourceflow.dto.ReservationDTO;
import com.github.acer20246.resourceflow.entity.Category;
import com.github.acer20246.resourceflow.entity.Reservation;
import com.github.acer20246.resourceflow.entity.Resource;
import com.github.acer20246.resourceflow.entity.ResourceSlot;
import com.github.acer20246.resourceflow.entity.User;
import com.github.acer20246.resourceflow.entity.Waitlist;
import com.github.acer20246.resourceflow.mapper.CategoryMapper;
import com.github.acer20246.resourceflow.mapper.ReservationMapper;
import com.github.acer20246.resourceflow.mapper.ResourceMapper;
import com.github.acer20246.resourceflow.mapper.ResourceSlotMapper;
import com.github.acer20246.resourceflow.mapper.UserMapper;
import com.github.acer20246.resourceflow.vo.ReservationVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDate;
import java.time.LocalTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReservationTxServiceTest {

    private static final long USER_ID = 70L;
    private static final long CATEGORY_ID = 1L;
    private static final long RESOURCE_ID = 1L;
    private static final long SLOT_ID = 10L;
    private static final long RESERVATION_ID = 100L;

    @Mock
    private ReservationMapper reservationMapper;
    @Mock
    private ResourceSlotMapper resourceSlotMapper;
    @Mock
    private ResourceMapper resourceMapper;
    @Mock
    private CategoryMapper categoryMapper;
    @Mock
    private UserMapper userMapper;

    @InjectMocks
    private ReservationTxService reservationTxService;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(reservationTxService, "initialStatus", "CONFIRMED");
        ReflectionTestUtils.setField(reservationTxService, "checkInGraceMinutes", 15L);
    }

    @Test
    @DisplayName("事务内幂等命中：请求一致时直接返回，不重复扣减名额")
    void createReturnsPersistedResultWithMatchingFingerprint() {
        ResourceSlot slot = bookableSlot();
        Reservation existing = reservation(SLOT_ID);
        when(resourceSlotMapper.selectByIdForUpdate(SLOT_ID)).thenReturn(slot);
        when(userMapper.lockById(USER_ID)).thenReturn(enabledUser());
        when(reservationMapper.selectOne(any())).thenReturn(existing);
        when(resourceSlotMapper.selectById(SLOT_ID)).thenReturn(slot);
        when(resourceMapper.selectById(RESOURCE_ID)).thenReturn(enabledResource());

        ReservationVO result = reservationTxService.create(USER_ID, request(SLOT_ID, RESOURCE_ID));

        assertThat(result.getReservationId()).isEqualTo(RESERVATION_ID);
        verify(resourceSlotMapper, never()).tryOccupy(anyLong());
        verify(reservationMapper, never()).insert(any(Reservation.class));
    }

    @Test
    @DisplayName("事务内幂等命中：请求时段不一致时拒绝返回旧预约")
    void createRejectsMismatchedFingerprintOnRaceRetry() {
        Reservation existing = reservation(SLOT_ID + 1);
        when(resourceSlotMapper.selectByIdForUpdate(SLOT_ID)).thenReturn(bookableSlot());
        when(userMapper.lockById(USER_ID)).thenReturn(enabledUser());
        when(reservationMapper.selectOne(any())).thenReturn(existing);

        assertThatThrownBy(() -> reservationTxService.create(USER_ID, request(SLOT_ID, RESOURCE_ID)))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getCode())
                .isEqualTo(ErrorCode.RESERVATION_REQUEST_CONFLICT);

        verify(resourceSlotMapper, never()).tryOccupy(anyLong());
        verify(reservationMapper, never()).insert(any(Reservation.class));
    }

    @Test
    @DisplayName("普通预约：研修室停用时即使时段可约也拒绝")
    void loadBookableSlotRejectsDisabledResource() {
        ResourceSlot slot = bookableSlot();
        Resource disabled = enabledResource();
        disabled.setStatus(Status.DISABLED);
        when(resourceSlotMapper.selectById(SLOT_ID)).thenReturn(slot);
        when(resourceMapper.selectById(RESOURCE_ID)).thenReturn(disabled);

        assertThatThrownBy(() -> reservationTxService.loadBookableSlot(RESOURCE_ID, SLOT_ID))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("研修室已停用");
    }

    @Test
    @DisplayName("普通预约：所属分类停用时即使研修室启用也拒绝")
    void loadBookableSlotRejectsDisabledCategory() {
        ResourceSlot slot = bookableSlot();
        Category disabledCategory = enabledCategory();
        disabledCategory.setStatus(Status.DISABLED);
        when(resourceSlotMapper.selectById(SLOT_ID)).thenReturn(slot);
        when(resourceMapper.selectById(RESOURCE_ID)).thenReturn(enabledResource());
        when(categoryMapper.selectById(CATEGORY_ID)).thenReturn(disabledCategory);

        assertThatThrownBy(() -> reservationTxService.loadBookableSlot(RESOURCE_ID, SLOT_ID))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("所属分类已停用");
    }

    @Test
    @DisplayName("加入候补：时段尚未约满时拒绝")
    void validateWaitlistSlotRequiresFullSlot() {
        when(resourceMapper.selectById(RESOURCE_ID)).thenReturn(enabledResource());
        when(categoryMapper.selectById(CATEGORY_ID)).thenReturn(enabledCategory());

        assertThatThrownBy(() -> reservationTxService.validateWaitlistSlot(bookableSlot()))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("尚未约满");
    }

    @Test
    @DisplayName("加入候补：时段已经开始时拒绝")
    void validateWaitlistSlotRejectsStartedSlot() {
        ResourceSlot started = bookableSlot();
        started.setSlotDate(LocalDate.now().minusDays(1));
        started.setStatus(ResourceSlotStatus.FULL);
        started.setReservedCount(1);
        when(resourceMapper.selectById(RESOURCE_ID)).thenReturn(enabledResource());
        when(categoryMapper.selectById(CATEGORY_ID)).thenReturn(enabledCategory());

        assertThatThrownBy(() -> reservationTxService.validateWaitlistSlot(started))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("不能预约已开始");
    }

    @Test
    @DisplayName("加入候补：资源启用且时段未来、确实已满时通过")
    void validateWaitlistSlotAcceptsFullFutureSlot() {
        ResourceSlot full = bookableSlot();
        full.setStatus(ResourceSlotStatus.FULL);
        full.setReservedCount(1);
        when(resourceMapper.selectById(RESOURCE_ID)).thenReturn(enabledResource());
        when(categoryMapper.selectById(CATEGORY_ID)).thenReturn(enabledCategory());

        assertThatCode(() -> reservationTxService.validateWaitlistSlot(full)).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("加锁顺序：直接预约必须先锁时段行 S，再锁用户行 U（防 ABBA 死锁）")
    void createLocksSlotBeforeUser() {
        stubCreateHappyPath();
        when(reservationMapper.selectOne(any())).thenReturn(null);

        reservationTxService.create(USER_ID, request(SLOT_ID, RESOURCE_ID));

        InOrder inOrder = inOrder(resourceSlotMapper, userMapper);
        inOrder.verify(resourceSlotMapper).selectByIdForUpdate(SLOT_ID);
        inOrder.verify(userMapper).lockById(USER_ID);
    }

    @Test
    @DisplayName("加锁顺序：候补递补同样先锁时段行 S，再锁用户行 U")
    void createFromWaitlistLocksSlotBeforeUser() {
        stubCreateHappyPath();
        Waitlist waitlist = new Waitlist();
        waitlist.setWaitlistId(99L);
        waitlist.setUserId(USER_ID);
        waitlist.setSlotId(SLOT_ID);

        reservationTxService.createFromWaitlist(waitlist);

        InOrder inOrder = inOrder(resourceSlotMapper, userMapper);
        inOrder.verify(resourceSlotMapper).selectByIdForUpdate(SLOT_ID);
        inOrder.verify(userMapper).lockById(USER_ID);
    }

    private void stubCreateHappyPath() {
        when(resourceSlotMapper.selectByIdForUpdate(SLOT_ID)).thenReturn(bookableSlot());
        when(resourceMapper.selectById(RESOURCE_ID)).thenReturn(enabledResource());
        when(categoryMapper.selectById(CATEGORY_ID)).thenReturn(enabledCategory());
        when(userMapper.lockById(USER_ID)).thenReturn(enabledUser());
        when(reservationMapper.selectUserOverlaps(any(), any(), any(), any(), any(), any())).thenReturn(null);
        when(resourceSlotMapper.tryOccupy(SLOT_ID)).thenReturn(1);
        when(reservationMapper.insert(any(Reservation.class))).thenReturn(1);
    }

    private ReservationDTO request(Long slotId, Long resourceId) {
        return ReservationDTO.builder()
                .resourceId(resourceId)
                .slotId(slotId)
                .requestId("req-tx-idempotent")
                .build();
    }

    private Reservation reservation(Long slotId) {
        Reservation reservation = new Reservation();
        reservation.setReservationId(RESERVATION_ID);
        reservation.setUserId(USER_ID);
        reservation.setSlotId(slotId);
        reservation.setRequestId("req-tx-idempotent");
        reservation.setStatus(ReservationStatus.CONFIRMED);
        return reservation;
    }

    private ResourceSlot bookableSlot() {
        ResourceSlot slot = new ResourceSlot();
        slot.setSlotId(SLOT_ID);
        slot.setResourceId(RESOURCE_ID);
        slot.setSlotDate(LocalDate.now().plusDays(1));
        slot.setStartTime(LocalTime.of(9, 0));
        slot.setEndTime(LocalTime.of(10, 0));
        slot.setBookingCapacity(1);
        slot.setReservedCount(0);
        slot.setStatus(ResourceSlotStatus.AVAILABLE);
        return slot;
    }

    private Resource enabledResource() {
        Resource resource = new Resource();
        resource.setResourceId(RESOURCE_ID);
        resource.setCategoryId(CATEGORY_ID);
        resource.setName("A101 研修室");
        resource.setStatus(Status.ENABLED);
        return resource;
    }

    private Category enabledCategory() {
        Category category = new Category();
        category.setCategoryId(CATEGORY_ID);
        category.setName("小型研讨室");
        category.setStatus(Status.ENABLED);
        return category;
    }

    private User enabledUser() {
        User user = new User();
        user.setUserId(USER_ID);
        user.setStatus(com.github.acer20246.resourceflow.common.enums.Status.ENABLED);
        return user;
    }
}
