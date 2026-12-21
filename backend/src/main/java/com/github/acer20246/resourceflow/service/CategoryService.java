package com.github.acer20246.resourceflow.service;

import com.github.acer20246.resourceflow.common.enums.Status;
import com.github.acer20246.resourceflow.dto.CategoryDTO;
import com.github.acer20246.resourceflow.vo.CategoryVO;

import java.util.List;

/**
 * 研修室分类服务，提供分类查询、维护、启停与删除能力。
 *
 * <p>分类与研修室存在关联关系；仍被研修室引用的分类不允许删除。</p>
 */
public interface CategoryService {

    /**
     * 查询全部分类。
     *
     * @return 按分类 ID 升序排列的分类列表；没有数据时返回空列表
     */
    List<CategoryVO> listCategories();

    /**
     * 新增分类，并将初始状态设置为启用。
     *
     * @param categoryDTO 分类名称与描述
     */
    void save(CategoryDTO categoryDTO);

    /**
     * 修改指定分类的名称与描述，并刷新更新时间。
     *
     * @param categoryId 分类 ID
     * @param categoryDTO 新的分类名称与描述
     */
    void update(Long categoryId, CategoryDTO categoryDTO);

    /**
     * 修改分类启用状态。
     *
     * @param categoryId 分类 ID
     * @param status 目标状态，{@code ENABLED} 表示启用，{@code DISABLED} 表示停用
     */
    void changeStatus(Long categoryId, Status status);

    /**
     * 删除指定分类。
     *
     * <p>删除前会锁定分类并检查关联研修室数量，避免删除仍被引用的分类。</p>
     *
     * @param categoryId 分类 ID
     */
    void delete(Long categoryId);
}
