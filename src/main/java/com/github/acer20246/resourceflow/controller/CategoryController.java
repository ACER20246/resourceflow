package com.github.acer20246.resourceflow.controller;

import com.github.acer20246.resourceflow.entity.Category;
import com.github.acer20246.resourceflow.service.CategoryService;
import com.github.acer20246.resourceflow.vo.CategoryVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/categories")
@Tag(name = "分类接口", description = "分类相关的操作")
@RequiredArgsConstructor
public class CategoryController {

    private final CategoryService categoryService;

    @Operation(summary = "获取分类列表", description = "获取分类列表接口")
    @GetMapping
    public List<CategoryVO> listCategories() {
        return categoryService.listCategories();
    }
}