package com.github.acer20246.resourceflow.service.impl;

import com.github.acer20246.resourceflow.common.enums.ErrorCode;
import com.github.acer20246.resourceflow.common.enums.ResourceSlotStatus;
import com.github.acer20246.resourceflow.common.enums.Status;
import com.github.acer20246.resourceflow.common.exception.BusinessException;
import com.github.acer20246.resourceflow.config.SlotAutoProperties;
import com.github.acer20246.resourceflow.entity.ResourceSlot;
import com.github.acer20246.resourceflow.mapper.ResourceMapper;
import com.github.acer20246.resourceflow.mapper.ResourceSlotMapper;
import com.github.acer20246.resourceflow.service.ReservationGuard;
import com.github.acer20246.resourceflow.vo.ResourceSlotVO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * {@link ResourceSlotServiceImpl} 单元测试：覆盖时段启用/停用的乐观锁并发控制。
 */
@ExtendWith(MockitoExtension.class)
class ResourceSlotServiceImplTest {

    @Mock
    private ResourceSlotMapper resourceSlotMapper;

    @Mock
    private ResourceMapper resourceMapper;

    @Mock
    private SlotAutoProperties properties;

    @Mock
    private ReservationGuard guard;

    @InjectMocks
    private ResourceSlotServiceImpl resourceSlotService;

    private ResourceSlot buildSlot(String status, int reservedCount, int capacity, int version) {
        ResourceSlot slot = new ResourceSlot();
        slot.setSlotId(1L);
        slot.setResourceId(2L);
        slot.setStatus(ResourceSlotStatus.valueOf(status));
        slot.setReservedCount(reservedCount);
        slot.setBookingCapacity(capacity);
        slot.setVersion(version);
        return slot;
    }

    @Test
    @DisplayName("停用时段：携带读取到的 version 更新，成功后版本号加一")
    void disableSlotUsesVersion() {
        when(resourceSlotMapper.selectById(1L)).thenReturn(buildSlot("AVAILABLE", 0, 1, 3));
        when(resourceSlotMapper.updateStatusWithVersion(1L, "DISABLED", 3)).thenReturn(1);

        ResourceSlotVO vo = resourceSlotService.changeStatus(1L, Status.DISABLED);

        assertThat(vo.getStatus()).isEqualTo(ResourceSlotStatus.DISABLED);
        assertThat(vo.getVersion()).isEqualTo(4);
        verify(resourceSlotMapper).updateStatusWithVersion(1L, "DISABLED", 3);
    }

    @Test
    @DisplayName("启用时段：未约满恢复 AVAILABLE，已约满恢复 FULL，不写入非法状态 ENABLED")
    void enableSlotRestoresValidStatus() {
        when(resourceSlotMapper.selectById(1L)).thenReturn(buildSlot("DISABLED", 0, 1, 0));
        when(resourceSlotMapper.updateStatusWithVersion(1L, "AVAILABLE", 0)).thenReturn(1);
        assertThat(resourceSlotService.changeStatus(1L, Status.ENABLED).getStatus()).isEqualTo(ResourceSlotStatus.AVAILABLE);

        when(resourceSlotMapper.selectById(2L)).thenReturn(buildSlot("DISABLED", 1, 1, 5));
        when(resourceSlotMapper.updateStatusWithVersion(2L, "FULL", 5)).thenReturn(1);
        assertThat(resourceSlotService.changeStatus(2L, Status.ENABLED).getStatus()).isEqualTo(ResourceSlotStatus.FULL);
    }

    @Test
    @DisplayName("并发冲突：version 不一致导致更新 0 行时抛出业务异常")
    void changeStatusThrowsWhenVersionConflict() {
        when(resourceSlotMapper.selectById(1L)).thenReturn(buildSlot("AVAILABLE", 0, 1, 7));
        when(resourceSlotMapper.updateStatusWithVersion(1L, "DISABLED", 7)).thenReturn(0);

        assertThatThrownBy(() -> resourceSlotService.changeStatus(1L, Status.DISABLED))
                .isInstanceOf(BusinessException.class)
                .satisfies(e -> assertThat(((BusinessException) e).getCode())
                        .isEqualTo(ErrorCode.RESOURCE_SLOT_CONCURRENT_MODIFIED));
    }

    @Test
    @DisplayName("状态未变化：直接返回，不执行更新")
    void changeStatusSkipsWhenStatusUnchanged() {
        when(resourceSlotMapper.selectById(1L)).thenReturn(buildSlot("DISABLED", 0, 1, 2));

        ResourceSlotVO vo = resourceSlotService.changeStatus(1L, Status.DISABLED);

        assertThat(vo.getStatus()).isEqualTo(ResourceSlotStatus.DISABLED);
        assertThat(vo.getVersion()).isEqualTo(2);
        verify(resourceSlotMapper, never()).updateStatusWithVersion(1L, "DISABLED", 2);
    }
}