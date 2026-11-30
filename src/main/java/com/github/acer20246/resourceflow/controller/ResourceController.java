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
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.web.bind.annotation.*;

@Slf4j
@RestController
@RequestMapping("/api/resources")
@Tag(name = "资源接口", description = "资源相关的操作")
@RequiredArgsConstructor
public class ResourceController {
    private final ResourceService resourceService;
    private final ResourceSlotService resourceSlotService;

    /**
     * 获取资源列表
     */
    @GetMapping
    @Operation(summary = "获取资源列表", description = "获取资源列表接口")
    public PageResult <ResourceVO> getResource(@ParameterObject ResourcePageQueryDTO queryDTO) {
        return resourceService.listResources(queryDTO);
    }

    @GetMapping("/{resourceId}")
    @Operation(summary = "查询资源详情")
    public ResourceVO getResource(@PathVariable Long resourceId) {
        return resourceService.getResource(resourceId);
    }
}