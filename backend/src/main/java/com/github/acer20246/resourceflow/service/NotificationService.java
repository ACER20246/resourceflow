package com.github.acer20246.resourceflow.service;

import com.github.acer20246.resourceflow.common.result.PageResult;
import com.github.acer20246.resourceflow.dto.NotificationPageQueryDTO;
import com.github.acer20246.resourceflow.vo.NotificationVO;

/**
 * 站内通知服务，负责当前用户的通知查询、未读数统计与已读标记。
 *
 * <p>所有操作均限定为当前登录用户本人，通知的读取与更新不会暴露其他用户的通知是否存在。</p>
 */
public interface NotificationService {

    /**
     * 分页查询当前用户的通知。
     *
     * @param query 分页与未读筛选条件；传 {@code null} 时使用默认条件
     * @param userId 当前用户 ID
     * @return 按创建时间倒序排列的通知分页结果
     */
    PageResult<NotificationVO> getMyNotifications(NotificationPageQueryDTO query, Long userId);

    /**
     * 统计当前用户的未读通知数量。
     *
     * @param userId 当前用户 ID
     * @return 未读通知数量
     */
    long countUnread(Long userId);

    /**
     * 将当前用户的一条通知标记为已读。
     *
     * <p>重复标记视为幂等成功；通知不存在或不属于当前用户时按不存在处理。</p>
     *
     * @param notificationId 通知 ID
     * @param userId 当前用户 ID
     */
    void markAsRead(Long notificationId, Long userId);

    /**
     * 将当前用户的全部未读通知标记为已读。
     *
     * @param userId 当前用户 ID
     * @return 本次实际更新的通知数量
     */
    int markAllAsRead(Long userId);
}
