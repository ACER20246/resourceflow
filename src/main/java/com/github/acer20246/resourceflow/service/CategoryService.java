package com.github.acer20246.resourceflow.service;

import com.github.acer20246.resourceflow.common.enums.Status;
import com.github.acer20246.resourceflow.dto.CategoryDTO;
import com.github.acer20246.resourceflow.vo.CategoryVO;

import java.util.List;

public interface CategoryService {
    List<CategoryVO> listCategories();

    void save(CategoryDTO categoryDTO);

    void update(Long categoryId, CategoryDTO categoryDTO);

    void changeStatus(Long categoryId, Status status);

    void delete(Long categoryId);
}
