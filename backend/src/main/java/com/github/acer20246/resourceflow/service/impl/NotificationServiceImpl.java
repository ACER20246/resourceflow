package com.github.acer20246.resourceflow.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.acer20246.resourceflow.common.enums.ErrorCode;
import com.github.acer20246.resourceflow.common.exception.BusinessException;
import com.github.acer20246.resourceflow.common.result.PageResult;
import com.github.acer20246.resourceflow.dto.NotificationPageQueryDTO;
import com.github.acer20246.resourceflow.entity.UserNotification;
import com.github.acer20246.resourceflow.mapper.UserNotificationMapper;
import com.github.acer20246.resourceflow.service.NotificationService;
import com.github.acer20246.resourceflow.vo.NotificationVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;

/**
 * 站内通知服务实现（用户维度过滤，已读更新使用条件更新保证幂等与归属安全）。
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class NotificationServiceImpl implements NotificationService {

    /** 已读标记。 */
    private static final int READ = 1;
    /** 未读标记。 */
    private static final int UNREAD = 0;
    /** 分页查询每页最大条数限制，防止大页码导致慢查询。 */
    private static final long MAX_PAGE_SIZE = 100;

    private final UserNotificationMapper userNotificationMapper;

    @Override
    public PageResult<NotificationVO> getMyNotifications(NotificationPageQueryDTO query, Long userId) {
        requireUserId(userId);
        NotificationPageQueryDTO safeQuery = query == null ? new NotificationPageQueryDTO() : query;
        long pageNum = safeQuery.getPage() == null || safeQuery.getPage() < 1 ? 1 : safeQuery.getPage();
        long rawPageSize = safeQuery.getPageSize() == null || safeQuery.getPageSize() < 1 ? 10 : safeQuery.getPageSize();
        long pageSize = Math.min(rawPageSize, MAX_PAGE_SIZE);

        LambdaQueryWrapper<UserNotification> wrapper = new LambdaQueryWrapper<UserNotification>()
                .eq(UserNotification::getUserId, userId)
                .eq(Boolean.TRUE.equals(safeQuery.getUnreadOnly()), UserNotification::getIsRead, UNREAD)
                .orderByDesc(UserNotification::getCreatedAt, UserNotification::getNotificationId);

        Page<UserNotification> resultPage = userNotificationMapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        List<NotificationVO> records = resultPage.getRecords() == null
                ? List.of()
                : resultPage.getRecords().stream().map(this::toVO).toList();
        return new PageResult<>(records, resultPage.getCurrent(), resultPage.getSize(), resultPage.getTotal());
    }

    @Override
    public long countUnread(Long userId) {
        requireUserId(userId);
        Long count = userNotificationMapper.selectCount(new LambdaQueryWrapper<UserNotification>()
                .eq(UserNotification::getUserId, userId)
                .eq(UserNotification::getIsRead, UNREAD));
        return count == null ? 0L : count;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void markAsRead(Long notificationId, Long userId) {
        requireUserId(userId);
        if (notificationId == null) {
            throw new BusinessException("通知ID不能为空", ErrorCode.BAD_REQUEST);
        }
        // 归属条件放进 WHERE，避免先查询后更新产生越权窗口。
        int updated = userNotificationMapper.update(null, new LambdaUpdateWrapper<UserNotification>()
                .eq(UserNotification::getNotificationId, notificationId)
                .eq(UserNotification::getUserId, userId)
                .eq(UserNotification::getIsRead, UNREAD)
                .set(UserNotification::getIsRead, READ));
        if (updated > 0) {
            return;
        }
        UserNotification existing = userNotificationMapper.selectById(notificationId);
        if (existing == null || !Objects.equals(existing.getUserId(), userId)) {
            throw new BusinessException(ErrorCode.NOTIFICATION_NOT_FOUND);
        }
        // 已读通知重复标记为幂等成功。
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int markAllAsRead(Long userId) {
        requireUserId(userId);
        return userNotificationMapper.update(null, new LambdaUpdateWrapper<UserNotification>()
                .eq(UserNotification::getUserId, userId)
                .eq(UserNotification::getIsRead, UNREAD)
                .set(UserNotification::getIsRead, READ));
    }

    private static void requireUserId(Long userId) {
        if (userId == null) {
            throw new BusinessException("用户ID不能为空", ErrorCode.BAD_REQUEST);
        }
    }

    private NotificationVO toVO(UserNotification notification) {
        return NotificationVO.builder()
                .notificationId(notification.getNotificationId())
                .type(notification.getType())
                .title(notification.getTitle())
                .content(notification.getContent())
                .isRead(notification.getIsRead())
                .createdAt(notification.getCreatedAt())
                .build();
    }
}
