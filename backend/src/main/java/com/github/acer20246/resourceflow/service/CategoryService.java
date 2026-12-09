package com.github.acer20246.resourceflow.service;

import com.github.acer20246.resourceflow.common.enums.Status;
import com.github.acer20246.resourceflow.dto.CategoryDTO;
import com.github.acer20246.resourceflow.vo.CategoryVO;

import java.util.List;

/**
 * 研修室分类服务：维护分类的查询、新增、修改、启停和删除。
 *
 * <p>分类名称需保持唯一；仍有关联研修室的分类不允许删除。</p>
 */
public interface CategoryService {
    /**
     * 查询全部分类，按分类 ID 升序返回。
     *
     * @return 分类列表
     */
    List<CategoryVO> listCategories();

    /**
     * 新增分类，新分类默认启用。
     *
     * @param categoryDTO 分类信息
     * @throws com.github.acer20246.resourceflow.common.exception.BusinessException
     *         分类名称已存在时抛出
     */
    void save(CategoryDTO categoryDTO);

    /**
     * 修改分类信息。
     *
     * @param categoryId  分类 ID
     * @param categoryDTO 新的分类信息
     * @throws com.github.acer20246.resourceflow.common.exception.BusinessException
     *         分类不存在时抛出
     */
    void update(Long categoryId, CategoryDTO categoryDTO);

    /**
     * 修改分类启用状态。
     *
     * @param categoryId 分类 ID
     * @param status     目标状态，不能为空
     * @throws com.github.acer20246.resourceflow.common.exception.BusinessException
     *         分类不存在或状态为空时抛出
     */
    void changeStatus(Long categoryId, Status status);

    /**
     * 删除分类。
     *
     * @param categoryId 分类 ID
     * @throws com.github.acer20246.resourceflow.common.exception.BusinessException
     *         分类不存在或仍有关联研修室时抛出
     */
    void delete(Long categoryId);
}