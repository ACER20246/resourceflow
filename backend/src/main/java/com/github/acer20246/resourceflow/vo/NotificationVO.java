package com.github.acer20246.resourceflow.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/** 用户站内通知视图。 */
@Schema(description = "用户站内通知详情")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class NotificationVO {

    /** 通知 ID */
    @Schema(description = "通知 ID")
    private Long notificationId;

    /** 通知类型：WAITLIST_PROMOTED / RESERVATION_EXPIRED */
    @Schema(description = "通知类型")
    private String type;

    /** 通知标题 */
    @Schema(description = "通知标题")
    private String title;

    /** 通知正文 */
    @Schema(description = "通知正文")
    private String content;

    /** 是否已读：0 未读 / 1 已读 */
    @Schema(description = "是否已读：0 未读 / 1 已读")
    private Integer isRead;

    /** 创建时间 */
    @Schema(description = "创建时间")
    private LocalDateTime createdAt;
}
