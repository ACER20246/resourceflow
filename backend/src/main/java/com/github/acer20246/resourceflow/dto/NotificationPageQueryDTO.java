package com.github.acer20246.resourceflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

/** 我的通知分页查询条件。 */
@Schema(description = "我的通知分页查询条件")
@Data
@EqualsAndHashCode(callSuper = true)
@NoArgsConstructor
@AllArgsConstructor
public class NotificationPageQueryDTO extends PageQuery {

    /** 是否仅查询未读通知：true 仅未读，false 或为空查询全部 */
    @Schema(description = "是否仅查询未读通知：true 仅未读，false 或为空查询全部")
    private Boolean unreadOnly;
}
