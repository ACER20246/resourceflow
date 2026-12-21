package com.github.acer20246.resourceflow.controller;

import com.github.acer20246.resourceflow.common.result.PageResult;
import com.github.acer20246.resourceflow.dto.ResourcePageQueryDTO;
import com.github.acer20246.resourceflow.service.ResourceService;
import com.github.acer20246.resourceflow.vo.ResourceVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * 资源查询接口（用户端，只读）。
 *
 * <p>提供 {@code /api/resources} 下的研修室资源分页查询与单资源详情查询能力。</p>
 */
@Validated
@Slf4j
@RestController
@RequestMapping("/api/resources")
@Tag(name = "资源接口", description = "资源相关的操作")
@RequiredArgsConstructor
public class ResourceController {
    private final ResourceService resourceService;
    /**
     * 按分类、名称和状态分页查询研修室资源。
     *
     * @param queryDTO 分页参数与可选筛选条件
     * @return 研修室资源分页结果
     */
    @GetMapping
    @Operation(summary = "获取资源列表", description = "获取资源列表接口")
    public PageResult <ResourceVO> getResource(@Valid @ParameterObject ResourcePageQueryDTO queryDTO) {
        return resourceService.listResources(queryDTO);
    }

    /**
     * 查询单个研修室资源详情，并补充分类名称。
     *
     * @param resourceId 资源 ID，必须为正数
     * @return 资源详情视图
     */
    @GetMapping("/{resourceId}")
    @Operation(summary = "查询资源详情")
    public ResourceVO getResource(@PathVariable @Positive(message = "资源 ID 必须为正数") Long resourceId) {
        return resourceService.getResource(resourceId);
    }
}