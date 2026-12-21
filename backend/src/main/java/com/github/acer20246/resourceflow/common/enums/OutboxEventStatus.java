package com.github.acer20246.resourceflow.common.enums;

/**
 * Outbox 模式事件状态。
 */
public enum OutboxEventStatus {

    /** 待发送：事件已落库，但尚未发送到消息队列。 */
    PENDING,
    /** 已发送：事件已成功发送到消息队列。 */
    SENT,
    /** 发送失败：事件发送到消息队列失败，需人工干预。 */
    DEAD;
}
