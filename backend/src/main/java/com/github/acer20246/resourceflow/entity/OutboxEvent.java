package com.github.acer20246.resourceflow.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.github.acer20246.resourceflow.common.enums.OutboxEventStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 本地消息表 Outbox 实体，对应表 outbox_event。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@TableName("outbox_event")
public class OutboxEvent {

    /**
     * 事件 ID，自增主键。
     */
    @TableId(value = "event_id", type = IdType.AUTO)
    private Long eventId;

    /**
     * 业务幂等键，唯一，如 WAITLIST_PROMOTED:101。
     */
    @TableField("event_key")
    private String eventKey;

    /**
     * 事件类型，如 WAITLIST_PROMOTED / RESERVATION_EXPIRED。
     */
    @TableField("event_type")
    private String eventType;

    /**
     * 通知快照 JSON：接收人、研修室、时段、预约 ID，可附带 traceId。
     */
    @TableField("payload")
    private String payload;

    /**
     * 状态：PENDING / SENT / DEAD。
     */
    @TableField("status")
    private OutboxEventStatus status;

    /**
     * 已重试次数。
     */
    @TableField("retry_count")
    private Integer retryCount;

    /**
     * 下次重试时间。
     */
    @TableField("next_retry_at")
    private LocalDateTime nextRetryAt;

    /**
     * 创建时间。
     */
    @TableField("created_at")
    private LocalDateTime createdAt;

    /**
     * 更新时间。
     */
    @TableField("updated_at")
    private LocalDateTime updatedAt;
}