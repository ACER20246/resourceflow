package com.github.acer20246.resourceflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 创建预约请求参数。
 *
 * <p>{@code requestId} 用于幂等：同一用户重复提交相同 requestId 只会生成一笔预约。</p>
 */
@Schema(description = "创建预约请求")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReservationDTO {
    /** 要预约的研修室 ID，必填 */
    @Schema(description = "研修室 ID", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "研修室 ID 不能为空")
    @Positive(message = "研修室 ID 必须为正数")
    private Long resourceId;

    /** 要预约的时间段 ID，必填 */
    @Schema(description = "时间段 ID", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "时间段 ID 不能为空")
    @Positive(message = "时间段 ID 必须为正数")
    private Long slotId;

    /** 客户端幂等请求号，必填；同一用户重复提交相同值只生成一笔预约 */
    @Schema(description = "客户端幂等请求号，重复提交返回同一笔预约", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "requestId 不能为空")
    @Size(max = 64, message = "requestId 长度不能超过 64 个字符")
    @Pattern(regexp = "^[A-Za-z0-9_-]+$", message = "requestId 只能包含字母、数字、下划线和短横线")
    private String requestId;

    /** 预约备注，可为空 */
    @Schema(description = "预约备注")
    @Size(max = 100, message = "预约备注长度不能超过 100 个字符")
    private String remark;
}
