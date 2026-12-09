package com.github.acer20246.resourceflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 创建或修改研修室资源的请求参数。
 */
@Data
@Schema(description = "资源信息")
@NoArgsConstructor
@AllArgsConstructor
public class ResourceDTO {
    /** 资源名称 */
    @NotBlank(message = "资源名称不能为空")
    @Size(max = 16, message = "资源名称长度不能超过 16 个字符")
    private String name;
    /** 资源说明，可为空 */
    @Size(max = 100, message = "资源说明长度不能超过 100 个字符")
    private String description;
    /** 所属分类 ID */
    @NotNull(message = "分类 ID 不能为空")
    @Positive(message = "分类 ID 必须为正数")
    private Long categoryId;
    /** 资源位置 */
    @NotBlank(message = "资源位置不能为空")
    @Size(max = 64, message = "资源位置长度不能超过 64 个字符")
    private String location;
    /** 可容纳人数 */
    @NotNull(message = "容纳人数不能为空")
    @Positive(message = "容纳人数必须大于 0")
    private Integer capacity;
}
