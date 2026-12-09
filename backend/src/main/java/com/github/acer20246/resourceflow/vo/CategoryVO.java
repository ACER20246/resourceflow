package com.github.acer20246.resourceflow.vo;

import com.github.acer20246.resourceflow.common.enums.Status;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 资源分类的响应视图。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CategoryVO {
    /** 分类 ID */
    private Long categoryId;
    /** 分类名称 */
    private String name;
    /** 分类说明 */
    private String description;
    /** 创建时间 */
    private LocalDateTime createdAt;
    /** 最后更新时间 */
    private LocalDateTime updatedAt;
    /** 分类状态：ENABLED 或 DISABLED */
    private Status status;
}
