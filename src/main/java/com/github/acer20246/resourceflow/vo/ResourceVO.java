package com.github.acer20246.resourceflow.vo;

import com.github.acer20246.resourceflow.common.enums.Status;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 研修室资源的响应视图。
 */
@Schema(description = "资源信息")
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class ResourceVO {
    /** 资源 ID */
    private Long resourceId;
    /** 资源名称 */
    private String name;
    /** 所属分类名称 */
    private String categoryName;
    /** 资源说明 */
    private String description;
    /** 所属分类 ID */
    private Long categoryId;
    /** 资源状态：ENABLED 或 DISABLED */
    private Status status;
    /** 创建时间 */
    private LocalDateTime createdAt;
    /** 最后更新时间 */
    private LocalDateTime updatedAt;
    /** 资源位置 */
    private String location;
    /** 可容纳人数 */
    private Integer capacity;
}
