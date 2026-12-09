package com.github.acer20246.resourceflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 创建或修改资源分类的请求参数。
 */
@Data
@Schema(description = "分类信息")
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CategoryDTO {
    /** 分类名称，不可与已有分类重名 */
    @Schema(description = "分类名称", example = "学习资料")
    @NotBlank(message = "分类名称不能为空")
    @Size(max = 16, message = "分类名称长度不能超过 16 个字符")
    private String name;
    /** 分类说明，可为空 */
    @Schema(description = "分类描述", example = "用于存放学习资料的分类")
    @Size(max = 128, message = "分类说明长度不能超过 128 个字符")
    private String description;
}
