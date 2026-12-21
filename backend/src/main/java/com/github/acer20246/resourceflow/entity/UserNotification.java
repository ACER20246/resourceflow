package com.github.acer20246.resourceflow.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 用户站内通知实体，对应表 user_notification。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@TableName("user_notification")
public class UserNotification {

    /**
     * 通知 ID，自增主键。
     */
    @TableId(value = "notification_id", type = IdType.AUTO)
    private Long notificationId;

    /**
     * 接收用户 ID。
     */
    @TableField("user_id")
    private Long userId;

    /**
     * 消费端幂等键，复用 outbox_event.event_key，唯一。
     */
    @TableField("event_key")
    private String eventKey;

    /**
     * 通知类型：WAITLIST_PROMOTED / RESERVATION_EXPIRED。
     */
    @TableField("type")
    private String type;

    /**
     * 通知标题。
     */
    @TableField("title")
    private String title;

    /**
     * 通知正文。
     */
    @TableField("content")
    private String content;

    /**
     * 是否已读：0 未读 / 1 已读。
     */
    @TableField("is_read")
    private Integer isRead;

    /**
     * 创建时间。
     */
    @TableField("created_at")
    private LocalDateTime createdAt;
}