package com.github.acer20246.resourceflow.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 加入候补队列的请求参数。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class WaitlistDTO {
    /** 候补的时间段 ID，必填 */
    @NotNull(message = "时间段 ID 不能为空")
    @Positive(message = "时间段 ID 必须为正数")
    private Long slotId;
    /** 客户端幂等请求号，必填；同一用户重复提交相同值不会重复入队 */
    @NotBlank(message = "requestId 不能为空")
    @Size(max = 64, message = "requestId 长度不能超过 64 个字符")
    @Pattern(regexp = "^[A-Za-z0-9_-]+$", message = "requestId 只能包含字母、数字、下划线和短横线")
    private String requestId;
}
