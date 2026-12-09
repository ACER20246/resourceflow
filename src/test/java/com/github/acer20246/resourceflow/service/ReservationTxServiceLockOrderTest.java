package com.github.acer20246.resourceflow.service;

import com.github.acer20246.resourceflow.common.enums.ResourceSlotStatus;
import com.github.acer20246.resourceflow.common.enums.Status;
import com.github.acer20246.resourceflow.dto.ReservationDTO;
import com.github.acer20246.resourceflow.entity.Category;
import com.github.acer20246.resourceflow.entity.Reservation;
import com.github.acer20246.resourceflow.entity.ResourceSlot;
import com.github.acer20246.resourceflow.entity.User;
import com.github.acer20246.resourceflow.entity.Waitlist;
import com.github.acer20246.resourceflow.mapper.CategoryMapper;
import com.github.acer20246.resourceflow.mapper.ReservationMapper;
import com.github.acer20246.resourceflow.mapper.ResourceMapper;
import com.github.acer20246.resourceflow.mapper.ResourceSlotMapper;
import com.github.acer20246.resourceflow.mapper.UserMapper;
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

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.when;

/**
 * 锁定预约创建入口的加锁顺序：必须先锁 resource_slot（S），再锁 user（U）。
 *
 * <p>递补路径在取消事务里已经持有 S，如果直接预约反过来先锁 U，两边会形成 ABBA。
 * 这个测试不验证并发结果，只锁住“顺序”这个前提，防止后续重构改回去。</p>
 */
@ExtendWith(MockitoExtension.class)
class ReservationTxServiceLockOrderTest {

    private static final long USER_ID = 7L;
    private static final long SLOT_ID = 10L;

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
    }

    @Test
    @DisplayName("直接预约：先锁时段行 S，再锁用户行 U")
    void createLocksSlotBeforeUser() {
        stubHappyPath();
        when(reservationMapper.selectOne(any())).thenReturn(null);

        reservationTxService.create(USER_ID, ReservationDTO.builder()
                .resourceId(1L)
                .slotId(SLOT_ID)
                .requestId("req-lock-order")
                .build());

        InOrder inOrder = inOrder(resourceSlotMapper, userMapper);
        inOrder.verify(resourceSlotMapper).selectByIdForUpdate(SLOT_ID);
        inOrder.verify(userMapper).lockById(USER_ID);
    }

    @Test
    @DisplayName("候补递补：同样先锁时段行 S，再锁用户行 U")
    void createFromWaitlistLocksSlotBeforeUser() {
        stubHappyPath();

        Waitlist waitlist = new Waitlist();
        waitlist.setWaitlistId(99L);
        waitlist.setUserId(USER_ID);
        waitlist.setSlotId(SLOT_ID);

        reservationTxService.createFromWaitlist(waitlist);

        InOrder inOrder = inOrder(resourceSlotMapper, userMapper);
        inOrder.verify(resourceSlotMapper).selectByIdForUpdate(SLOT_ID);
        inOrder.verify(userMapper).lockById(USER_ID);
    }

    private void stubHappyPath() {
        when(resourceSlotMapper.selectByIdForUpdate(SLOT_ID)).thenReturn(bookableSlot());
        com.github.acer20246.resourceflow.entity.Resource resource =
                new com.github.acer20246.resourceflow.entity.Resource();
        resource.setResourceId(1L);
        resource.setCategoryId(1L);
        resource.setStatus(Status.ENABLED);
        when(resourceMapper.selectById(1L)).thenReturn(resource);
        Category category = new Category();
        category.setCategoryId(1L);
        category.setStatus(Status.ENABLED);
        when(categoryMapper.selectById(1L)).thenReturn(category);
        when(userMapper.lockById(USER_ID)).thenReturn(enabledUser());
        when(reservationMapper.selectUserOverlaps(any(), any(), any(), any(), any(), any())).thenReturn(null);
        when(resourceSlotMapper.tryOccupy(SLOT_ID)).thenReturn(1);
        when(reservationMapper.insert(any(Reservation.class))).thenReturn(1);
    }

    private ResourceSlot bookableSlot() {
        ResourceSlot slot = new ResourceSlot();
        slot.setSlotId(SLOT_ID);
        slot.setResourceId(1L);
        slot.setSlotDate(LocalDate.now().plusDays(1));
        slot.setStartTime(LocalTime.of(9, 0));
        slot.setEndTime(LocalTime.of(10, 0));
        slot.setBookingCapacity(10);
        slot.setReservedCount(0);
        slot.setStatus(ResourceSlotStatus.AVAILABLE);
        return slot;
    }

    private User enabledUser() {
        User user = new User();
        user.setUserId(USER_ID);
        user.setStatus(com.github.acer20246.resourceflow.common.enums.Status.ENABLED);
        return user;
    }
}