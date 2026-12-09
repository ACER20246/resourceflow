package com.github.acer20246.resourceflow.dto;

import com.github.acer20246.resourceflow.common.enums.Status;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 资源分页查询条件，各字段均可选，为空时不过滤该条件。
 */
@Data
@Schema(description = "资源分页查询条件")
@NoArgsConstructor
@AllArgsConstructor
public class ResourcePageQueryDTO extends PageQuery{
    /** 资源名称，支持模糊匹配 */
    @Schema(description = "资源名称，模糊匹配")
    @Size(max = 16, message = "资源名称长度不能超过 16 个字符")
    private String name;

    /** 所属分类 ID，精确匹配 */
    @Schema(description = "分类 ID")
    @Positive(message = "分类 ID 必须为正数")
    private Long categoryId;

    /** 资源状态，精确匹配 */
    @Schema(description = "状态：ENABLED 或 DISABLED")
    private Status status;
}