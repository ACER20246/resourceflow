package com.github.acer20246.resourceflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.github.acer20246.resourceflow.entity.Category;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

/** 研修室分类数据访问接口（{@code category} 表）。 */
@Mapper
public interface CategoryMapper extends BaseMapper<Category> {

    /**
     * 排他锁定分类行（FOR UPDATE），删除分类时防止并发挂入新资源。
     *
     * @param categoryId 分类 ID
     * @return 锁定的分类；不存在时返回 {@code null}
     */
    @Select("SELECT * FROM category WHERE category_id = #{categoryId} FOR UPDATE")
    Category lockById(Long categoryId);

    /**
     * 共享锁定分类行（FOR SHARE），允许并发新增或修改资源，但互斥分类删除。
     *
     * @param categoryId 分类 ID
     * @return 锁定的分类；不存在时返回 {@code null}
     */
    @Select("SELECT * FROM category WHERE category_id = #{categoryId} FOR SHARE")
    Category lockSharedById(Long categoryId);
}
