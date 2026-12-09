package com.github.acer20246.resourceflow.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.github.acer20246.resourceflow.common.enums.Status;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 研修室资源实体，对应 {@code resource} 表。
 *
 * <p>描述可预约的研修室及其所属分类、位置和物理容量；名称与位置组合唯一。</p>
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Resource {
    /** 研修室 ID，数据库自增主键 */
    @TableId(value = "resource_id",type = IdType.AUTO)
    private Long resourceId;
    /** 研修室名称，不能为空 */
    private String name;
    /** 研修室说明 */
    private String description;
    /** 所属分类 ID */
    private Long categoryId;
    /** 状态：ENABLED/DISABLED，仅启用状态可被预约 */
    private Status status;
    /** 创建时间 */
    private LocalDateTime createdAt;
    /** 更新时间 */
    private LocalDateTime updatedAt;
    /** 研修室位置，不能为空 */
    private String location;
    /** 研修室物理容纳人数，必须大于 0 */
    private Integer capacity;
}
