package com.github.acer20246.resourceflow.controller.admin;

import com.github.acer20246.resourceflow.common.enums.Status;
import com.github.acer20246.resourceflow.dto.CategoryDTO;
import com.github.acer20246.resourceflow.service.CategoryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

@Slf4j
@RestController
@RequestMapping("/api/admin/categories")
@Tag(name = "管理员-分类接口", description = "管理员分类维护相关操作")
@RequiredArgsConstructor
public class AdminCategoryController {

    private final CategoryService categoryService;

    @PostMapping
    @Operation(summary = "新增分类", description = "新增分类接口")
    public void addCategory(@RequestBody CategoryDTO categoryDTO) {
        log.info("新增分类：{}", categoryDTO);
        categoryService.save(categoryDTO);
    }

    @PatchMapping("/{categoryId}")
    @Operation(summary = "修改分类", description = "修改分类接口")
    public void updateCategory(@PathVariable Long categoryId, @RequestBody CategoryDTO categoryDTO) {
        log.info("修改分类：{}，数据：{}", categoryId, categoryDTO);
        // 实现修改分类的逻辑
        categoryService.update(categoryId, categoryDTO);
    }

    @DeleteMapping("/{categoryId}")
    @Operation(summary = "删除分类", description = "删除分类接口")
    public void deleteCategory(@PathVariable Long categoryId) {
        // 实现删除分类的逻辑
        categoryService.delete(categoryId);
    }

    @PatchMapping("/{categoryId}/status")
    @Operation(summary = "修改分类状态", description = "修改分类状态接口，status 为 ENABLED 或 DISABLED")
    public void changeCategoryStatus(@PathVariable Long categoryId, @RequestParam Status status) {
        log.info("修改分类状态：{}，状态：{}", categoryId, status);
        // 实现修改分类状态的逻辑
        categoryService.changeStatus(categoryId, status);
    }
}