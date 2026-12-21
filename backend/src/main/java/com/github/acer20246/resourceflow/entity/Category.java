package com.github.acer20246.resourceflow.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.github.acer20246.resourceflow.common.enums.Status;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/** 研修室分类实体（{@code category} 表）。 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Category {
    /** 分类 ID，数据库自增主键 */
    @TableId(value = "category_id", type = IdType.AUTO)
    private Long categoryId;

    /** 分类名称，不能为空且唯一 */
    private String name;

    /** 分类说明 */
    private String description;

    /** 创建时间 */
    private LocalDateTime createdAt;

    /** 更新时间 */
    private LocalDateTime updatedAt;

    /** 状态：ENABLED/DISABLED */
    private Status status;
}
