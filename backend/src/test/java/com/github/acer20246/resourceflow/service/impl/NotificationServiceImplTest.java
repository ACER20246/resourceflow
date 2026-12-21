package com.github.acer20246.resourceflow.service.impl;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.acer20246.resourceflow.common.enums.ErrorCode;
import com.github.acer20246.resourceflow.common.exception.BusinessException;
import com.github.acer20246.resourceflow.common.result.PageResult;
import com.github.acer20246.resourceflow.dto.NotificationPageQueryDTO;
import com.github.acer20246.resourceflow.entity.UserNotification;
import com.github.acer20246.resourceflow.mapper.UserNotificationMapper;
import com.github.acer20246.resourceflow.vo.NotificationVO;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** {@link NotificationServiceImpl} 分页、未读统计与已读标记单元测试。 */
@ExtendWith(MockitoExtension.class)
class NotificationServiceImplTest {

    @Mock
    private UserNotificationMapper userNotificationMapper;

    @InjectMocks
    private NotificationServiceImpl notificationService;

    /**
     * MyBatis-Plus 的 Lambda 条件依赖实体的 TableInfo 缓存，
     * 纯单元测试环境中需要手动初始化。
     */
    @BeforeAll
    static void initTableInfo() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""), UserNotification.class);
    }

    @Test
    @DisplayName("分页查询：默认页码，超过上限的每页条数裁剪为 100，并映射 VO")
    @SuppressWarnings("unchecked")
    void getMyNotificationsMapsPageAndCapsPageSize() {
        NotificationPageQueryDTO query = new NotificationPageQueryDTO();
        query.setPageSize(500);

        UserNotification notification = UserNotification.builder()
                .notificationId(7L)
                .userId(2L)
                .type("WAITLIST_PROMOTED")
                .title("候补递补成功")
                .content("您已成功递补研修室 A101")
                .isRead(0)
                .createdAt(LocalDateTime.of(2026, 12, 17, 9, 30))
                .build();
        Page<UserNotification> dbPage = new Page<>(1, 100);
        dbPage.setRecords(List.of(notification));
        dbPage.setTotal(1L);
        when(userNotificationMapper.selectPage(any(Page.class), any())).thenReturn(dbPage);

        PageResult<NotificationVO> result = notificationService.getMyNotifications(query, 2L);

        assertThat(result.page()).isEqualTo(1L);
        assertThat(result.pageSize()).isEqualTo(100L);
        assertThat(result.total()).isEqualTo(1L);
        assertThat(result.records()).hasSize(1);
        NotificationVO vo = result.records().getFirst();
        assertThat(vo.getNotificationId()).isEqualTo(7L);
        assertThat(vo.getType()).isEqualTo("WAITLIST_PROMOTED");
        assertThat(vo.getIsRead()).isZero();
    }

    @Test
    @DisplayName("标记已读：归属条件更新命中时直接成功")
    void markAsReadSucceedsWhenUpdated() {
        when(userNotificationMapper.update(isNull(), any())).thenReturn(1);

        assertThatCode(() -> notificationService.markAsRead(7L, 2L)).doesNotThrowAnyException();

        verify(userNotificationMapper).update(isNull(), any());
        verify(userNotificationMapper, never()).selectById(any());
    }

    @Test
    @DisplayName("标记已读：通知不属于当前用户时按不存在处理")
    void markAsReadRejectsOtherUsersNotification() {
        when(userNotificationMapper.update(isNull(), any())).thenReturn(0);
        when(userNotificationMapper.selectById(7L)).thenReturn(UserNotification.builder()
                .notificationId(7L).userId(3L).isRead(0).build());

        assertThatThrownBy(() -> notificationService.markAsRead(7L, 2L))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getCode())
                .isEqualTo(ErrorCode.NOTIFICATION_NOT_FOUND);
    }

    @Test
    @DisplayName("标记已读：本人已读通知重复标记为幂等成功")
    void markAsReadIsIdempotentForAlreadyReadNotification() {
        when(userNotificationMapper.update(isNull(), any())).thenReturn(0);
        when(userNotificationMapper.selectById(7L)).thenReturn(UserNotification.builder()
                .notificationId(7L).userId(2L).isRead(1).build());

        assertThatCode(() -> notificationService.markAsRead(7L, 2L)).doesNotThrowAnyException();
    }
}
