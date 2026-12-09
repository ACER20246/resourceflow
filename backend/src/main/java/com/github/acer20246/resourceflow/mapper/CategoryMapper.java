package com.github.acer20246.resourceflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.github.acer20246.resourceflow.entity.Category;
import org.apache.ibatis.annotations.Mapper;

/**
 * 研修室分类数据访问接口，对应 {@code category} 表。
 *
 * <p>仅使用 MyBatis-Plus 提供的通用 CRUD，无自定义 SQL。</p>
 */
@Mapper
public interface CategoryMapper extends BaseMapper<Category> {
}
