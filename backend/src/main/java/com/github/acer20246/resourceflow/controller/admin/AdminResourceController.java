package com.github.acer20246.resourceflow.controller.admin;

import com.github.acer20246.resourceflow.common.annotation.AuditLog;
import com.github.acer20246.resourceflow.dto.ResourceDTO;
import com.github.acer20246.resourceflow.dto.ResourceSlotDTO;
import com.github.acer20246.resourceflow.service.ResourceService;
import com.github.acer20246.resourceflow.service.ResourceSlotService;
import com.github.acer20246.resourceflow.vo.ResourceSlotVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * 管理员资源维护接口。
 *
 * <p>提供 {@code /api/admin/resources} 下的研修室资源新增、修改、逻辑停用、启停用及单时段新增能力。</p>
 */
@Validated
@Slf4j
@RestController
@RequestMapping("/api/admin/resources")
@Tag(name = "管理员-资源接口", description = "管理员资源维护相关操作")
@RequiredArgsConstructor
public class AdminResourceController {
    private final ResourceService resourceService;
    private final ResourceSlotService resourceSlotService;

    /**
     * 新增研修室资源，初始状态为启用。
     *
     * @param resourceDTO 资源名称、分类、位置、容纳人数及描述
     */
    @PostMapping
    @Operation(summary = "新增资源列表", description = "新增资源列表接口")
    @AuditLog(module = "RESOURCE", operation = "CREATE", targetType = "RESOURCE")
    public void addResource(@Valid @RequestBody ResourceDTO resourceDTO) {
        log.info("新增资源：{}", resourceDTO);
        resourceService.addResource(resourceDTO);
    }

    /**
     * 修改指定研修室资源的基础信息。
     *
     * @param resourceId 资源 ID，必须为正数
     * @param resourceDTO 新的资源名称、分类、位置、容纳人数及描述
     */
    @PatchMapping("/{resourceId}")
    @Operation(summary = "修改资源列表", description = "修改资源列表接口")
    @AuditLog(module = "RESOURCE", operation = "UPDATE", targetType = "RESOURCE", targetId = "#resourceId")
    public void updateResource(@PathVariable @Positive(message = "资源 ID 必须为正数") Long resourceId, @Valid @RequestBody ResourceDTO resourceDTO) {
        log.info("修改资源：{}", resourceDTO);
        resourceService.updateResource(resourceId, resourceDTO);
    }

    /**
     * 逻辑停用指定研修室资源，保留历史预约与候补关联。
     *
     * @param resourceId 资源 ID，必须为正数
     */
    @DeleteMapping("/{resourceId}")
    @Operation(summary = "删除资源列表", description = "删除资源列表接口")
    @AuditLog(module = "RESOURCE", operation = "DELETE", targetType = "RESOURCE", targetId = "#resourceId")
    public void deleteResource(@PathVariable @Positive(message = "资源 ID 必须为正数") Long resourceId) {
        log.info("删除资源：{}", resourceId);
        resourceService.deleteResource(resourceId);
    }

    /**
     * 为指定研修室新增可预约时段。
     *
     * <p>当前仅支持单时段排他独占，且新时段不得与该研修室当日已有时段重叠。</p>
     *
     * @param resourceId 研修室资源 ID，必须为正数
     * @param slotDTO 时段日期、开始时间、结束时间及可选容纳人数
     * @return 新建时段的详情，初始状态为 {@code AVAILABLE}
     */
    @PostMapping("/{resourceId}/slots")
    @Operation(summary = "预约资源时段")
    @AuditLog(module = "RESOURCE_SLOT", operation = "CREATE", targetType = "RESOURCE_SLOT", targetId = "#result?.slotId")
    public ResourceSlotVO reserveResourceSlot(
            @PathVariable @Positive(message = "资源 ID 必须为正数") Long resourceId,
            @Valid @RequestBody ResourceSlotDTO slotDTO) {
        log.info("预约资源时段, resourceId: {}, slotDTO: {}", resourceId, slotDTO);
        return resourceSlotService.addResourceSlot(resourceId, slotDTO);
    }

    /**
     * 修改指定研修室资源的启用状态。
     *
     * @param resourceId 资源 ID，必须为正数
     * @param status 目标状态名称，支持不区分大小写的 {@code ENABLED} 或 {@code DISABLED}
     */
    @PatchMapping("/{resourceId}/status")
    @Operation(summary = "修改资源状态", description = "修改资源状态接口，status 为 ENABLED 或 DISABLED")
    @AuditLog(module = "RESOURCE", operation = "CHANGE_STATUS", targetType = "RESOURCE", targetId = "#resourceId")
    public void changeResourceStatus(
            @PathVariable @Positive(message = "资源 ID 必须为正数") Long resourceId,
            @RequestParam @NotBlank(message = "资源状态不能为空") String status) {
        log.info("修改资源状态：{}，状态：{}", resourceId, status);
        resourceService.changeResourceStatus(resourceId, status);
    }
}