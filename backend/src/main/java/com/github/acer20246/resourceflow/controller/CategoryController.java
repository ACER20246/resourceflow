package com.github.acer20246.resourceflow.controller;

import com.github.acer20246.resourceflow.service.CategoryService;
import com.github.acer20246.resourceflow.vo.CategoryVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 分类查询接口（用户端，只读）。
 *
 * <p>提供 {@code /api/categories} 下的研修室分类列表查询能力。</p>
 */
@Slf4j
@RestController
@RequestMapping("/api/categories")
@Tag(name = "分类接口", description = "分类相关的操作")
@RequiredArgsConstructor
public class CategoryController {

    private final CategoryService categoryService;

    /**
     * 查询全部研修室分类。
     *
     * @return 按分类 ID 升序排列的分类列表；没有数据时返回空列表
     */
    @Operation(summary = "获取分类列表", description = "获取分类列表接口")
    @GetMapping
    public List<CategoryVO> listCategories() {
        return categoryService.listCategories();
    }
}