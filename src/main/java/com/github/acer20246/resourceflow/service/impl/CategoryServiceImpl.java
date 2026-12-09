package com.github.acer20246.resourceflow.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.github.acer20246.resourceflow.common.enums.ErrorCode;
import com.github.acer20246.resourceflow.common.enums.Status;
import com.github.acer20246.resourceflow.common.exception.BusinessException;
import com.github.acer20246.resourceflow.dto.CategoryDTO;
import com.github.acer20246.resourceflow.entity.Category;
import com.github.acer20246.resourceflow.entity.Resource;
import com.github.acer20246.resourceflow.mapper.CategoryMapper;
import com.github.acer20246.resourceflow.mapper.ResourceMapper;
import com.github.acer20246.resourceflow.service.CategoryService;
import com.github.acer20246.resourceflow.vo.CategoryVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 分类服务实现。
 *
 * <p>分类名称在写入前做存在性校验，并发场景由数据库唯一约束兜底；
 * 删除前会检查是否仍有关联研修室。</p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class CategoryServiceImpl implements CategoryService {
    private final CategoryMapper categoryMapper;
    private final ResourceMapper resourceMapper;

    @Override
    public List<CategoryVO> listCategories() {
        List<Category> category = categoryMapper.selectList(new LambdaQueryWrapper<Category>()
                .orderByAsc(Category::getCategoryId));
        return category.stream().map(this::convertToCategoryVO).toList();
    }

    private CategoryVO convertToCategoryVO(Category category) {
        return CategoryVO.builder()
                .categoryId(category.getCategoryId())
                .name(category.getName())
                .description(category.getDescription())
                .createdAt(category.getCreatedAt())
                .updatedAt(category.getUpdatedAt())
                .status(category.getStatus())
                .build();
    }

    @Override
    public void save(CategoryDTO categoryDTO) {

        Long duplicateCount = categoryMapper.selectCount(new LambdaQueryWrapper<Category>()
                .eq(Category::getName, categoryDTO.getName()));
        if (duplicateCount > 0) {
            throw new BusinessException(ErrorCode.CATEGORY_NAME_EXISTS);
        }
        Category category = new Category();
        BeanUtils.copyProperties(categoryDTO, category);
        category.setCreatedAt(LocalDateTime.now());
        category.setUpdatedAt(LocalDateTime.now());
        category.setStatus(Status.ENABLED);
        categoryMapper.insert(category);
    }

    @Override
    public void update(Long categoryId, CategoryDTO categoryDTO) {
        Category category = categoryMapper.selectById(categoryId);
        if (category == null) {
            throw new BusinessException(ErrorCode.CATEGORY_NOT_FOUND);
        }
        BeanUtils.copyProperties(categoryDTO, category);
        category.setUpdatedAt(LocalDateTime.now());
        categoryMapper.updateById(category);
    }

    @Override
    public void changeStatus(Long categoryId, Status status) {
        if (status == null) {
            throw new BusinessException("分类状态不能为空", ErrorCode.BAD_REQUEST);
        }
        Category category = categoryMapper.selectById(categoryId);
        if (category == null) {
            throw new BusinessException(ErrorCode.CATEGORY_NOT_FOUND);
        }
        category.setStatus(status);
        category.setUpdatedAt(LocalDateTime.now());
        categoryMapper.updateById(category);
    }

    @Override
    public void delete(Long categoryId) {
        Category category = categoryMapper.selectById(categoryId);
        if (category == null) {
            throw new BusinessException(ErrorCode.CATEGORY_NOT_FOUND);
        }
        List<Resource> resources = resourceMapper.selectList(new LambdaQueryWrapper<Resource>()
                .eq(Resource::getCategoryId, categoryId));
        if (!resources.isEmpty()) {
            throw new BusinessException(ErrorCode.CATEGORY_HAS_RESOURCES);
        }
        categoryMapper.deleteById(categoryId);
    }
}
