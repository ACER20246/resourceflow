package com.github.acer20246.resourceflow.controller;

import com.github.acer20246.resourceflow.common.result.PageResult;
import com.github.acer20246.resourceflow.common.utils.SecurityUtils;
import com.github.acer20246.resourceflow.dto.NotificationPageQueryDTO;
import com.github.acer20246.resourceflow.service.NotificationService;
import com.github.acer20246.resourceflow.vo.NotificationVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 站内通知接口（用户端）。
 *
 * <p>提供 {@code /api/notifications} 下本人通知的分页查询、未读数统计与已读标记能力。</p>
 */
@Validated
@Slf4j
@RestController
@RequestMapping("/api/notifications")
@Tag(name = "站内通知", description = "站内通知相关接口")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService notificationService;

    /**
     * 分页查询当前用户的通知。
     *
     * @param query 分页及未读/全部筛选条件
     * @return 当前用户的通知分页结果，按创建时间倒序排列
     */
    @GetMapping("/me")
    @Operation(summary = "获取我的通知")
    public PageResult<NotificationVO> getMyNotifications(@Valid NotificationPageQueryDTO query) {
        log.info("获取我的通知, query: {}", query);
        return notificationService.getMyNotifications(query, SecurityUtils.currentUserId());
    }

    /**
     * 查询当前用户的未读通知红点数。
     *
     * @return 未读通知数量
     */
    @GetMapping("/unread-count")
    @Operation(summary = "获取未读通知数量")
    public long getUnreadCount() {
        log.info("获取未读通知数量");
        return notificationService.countUnread(SecurityUtils.currentUserId());
    }

    /**
     * 将当前用户的一条通知标记为已读。
     *
     * @param notificationId 通知 ID，必须为正数
     */
    @PatchMapping("/{notificationId}/read")
    @Operation(summary = "标记通知已读")
    public void markAsRead(@PathVariable @Positive(message = "通知 ID 必须为正数") Long notificationId) {
        log.info("标记通知已读, notificationId: {}", notificationId);
        notificationService.markAsRead(notificationId, SecurityUtils.currentUserId());
    }

    /**
     * 将当前用户的全部未读通知标记为已读。
     *
     * @return 本次实际更新的通知数量
     */
    @PostMapping("/read-all")
    @Operation(summary = "全部标记已读")
    public int markAllAsRead() {
        log.info("全部标记通知已读");
        return notificationService.markAllAsRead(SecurityUtils.currentUserId());
    }
}
