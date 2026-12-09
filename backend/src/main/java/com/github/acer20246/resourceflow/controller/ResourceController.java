package com.github.acer20246.resourceflow.controller;

import com.github.acer20246.resourceflow.common.result.PageResult;
import com.github.acer20246.resourceflow.dto.ResourcePageQueryDTO;
import com.github.acer20246.resourceflow.dto.ResourceSlotDTO;
import com.github.acer20246.resourceflow.service.ResourceService;
import com.github.acer20246.resourceflow.service.ResourceSlotService;
import com.github.acer20246.resourceflow.vo.ResourceSlotVO;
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
 * <p>基础路径 {@code /api/resources}，允许匿名访问；资源的维护由管理端
 * {@code AdminResourceController} 负责。</p>
 */
@Validated
@Slf4j
@RestController
@RequestMapping("/api/resources")
@Tag(name = "资源接口", description = "资源相关的操作")
@RequiredArgsConstructor
public class ResourceController {
    private final ResourceService resourceService;
    private final ResourceSlotService resourceSlotService;

    /**
     * 分页查询资源列表。
     *
     * @param queryDTO 分页与过滤条件
     * @return 资源分页结果
     */
    @GetMapping
    @Operation(summary = "获取资源列表", description = "获取资源列表接口")
    public PageResult <ResourceVO> getResource(@Valid @ParameterObject ResourcePageQueryDTO queryDTO) {
        return resourceService.listResources(queryDTO);
    }

    /**
     * 查询单个资源的详情。
     *
     * @param resourceId 资源 ID
     * @return 资源详情
     */
    @GetMapping("/{resourceId}")
    @Operation(summary = "查询资源详情")
    public ResourceVO getResource(@PathVariable @Positive(message = "资源 ID 必须为正数") Long resourceId) {
        return resourceService.getResource(resourceId);
    }
}