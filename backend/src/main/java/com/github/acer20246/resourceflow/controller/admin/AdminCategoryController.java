package com.github.acer20246.resourceflow.controller.admin;

import com.github.acer20246.resourceflow.common.annotation.AuditLog;
import com.github.acer20246.resourceflow.common.enums.Status;
import com.github.acer20246.resourceflow.dto.CategoryDTO;
import com.github.acer20246.resourceflow.service.CategoryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * 管理员分类维护接口。
 *
 * <p>提供 {@code /api/admin/categories} 下的分类新增、修改、删除与启停用能力；删除仍关联资源的分类会被拒绝。</p>
 */
@Validated
@Slf4j
@RestController
@RequestMapping("/api/admin/categories")
@Tag(name = "管理员-分类接口", description = "管理员分类维护相关操作")
@RequiredArgsConstructor
public class AdminCategoryController {

    private final CategoryService categoryService;

    /**
     * 新增研修室分类，初始状态为启用。
     *
     * @param categoryDTO 分类名称与描述
     */
    @PostMapping
    @Operation(summary = "新增分类", description = "新增分类接口")
    @AuditLog(module = "CATEGORY", operation = "CREATE", targetType = "CATEGORY")
    public void addCategory(@Valid @RequestBody CategoryDTO categoryDTO) {
        log.info("新增分类：{}", categoryDTO);
        categoryService.save(categoryDTO);
    }

    /**
     * 修改指定分类的名称与描述。
     *
     * @param categoryId 分类 ID，必须为正数
     * @param categoryDTO 新的分类名称与描述
     */
    @PatchMapping("/{categoryId}")
    @Operation(summary = "修改分类", description = "修改分类接口")
    @AuditLog(module = "CATEGORY", operation = "UPDATE", targetType = "CATEGORY", targetId = "#categoryId")
    public void updateCategory(@PathVariable @Positive(message = "分类 ID 必须为正数") Long categoryId, @Valid @RequestBody CategoryDTO categoryDTO) {
        log.info("修改分类：{}，数据：{}", categoryId, categoryDTO);
        categoryService.update(categoryId, categoryDTO);
    }

    /**
     * 删除指定分类。
     *
     * @param categoryId 分类 ID，必须为正数
     */
    @DeleteMapping("/{categoryId}")
    @Operation(summary = "删除分类", description = "删除分类接口")
    @AuditLog(module = "CATEGORY", operation = "DELETE", targetType = "CATEGORY", targetId = "#categoryId")
    public void deleteCategory(@PathVariable @Positive(message = "分类 ID 必须为正数") Long categoryId) {
        categoryService.delete(categoryId);
    }

    /**
     * 修改指定分类的启用状态。
     *
     * @param categoryId 分类 ID，必须为正数
     * @param status 目标状态，{@code ENABLED} 或 {@code DISABLED}
     */
    @PatchMapping("/{categoryId}/status")
    @Operation(summary = "修改分类状态", description = "修改分类状态接口，status 为 ENABLED 或 DISABLED")
    @AuditLog(module = "CATEGORY", operation = "CHANGE_STATUS", targetType = "CATEGORY", targetId = "#categoryId")
    public void changeCategoryStatus(
            @PathVariable @Positive(message = "分类 ID 必须为正数") Long categoryId, @RequestParam Status status) {
        log.info("修改分类状态：{}，状态：{}", categoryId, status);
        categoryService.changeStatus(categoryId, status);
    }
}