package com.github.acer20246.resourceflow.controller.admin;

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
 * <p>基础路径 {@code /api/admin/resources}，由安全配置限制为 ADMIN 角色，
 * 负责资源的增删改、状态调整以及为资源新增可预约时段；用户端的资源查询
 * 由 {@code ResourceController} 提供。</p>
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
     * 新增资源。
     *
     * @param resourceDTO 资源信息
     */
    @PostMapping
    @Operation(summary = "新增资源列表", description = "新增资源列表接口")
    public void addResource(@Valid @RequestBody ResourceDTO resourceDTO) {
        log.info("新增资源：{}", resourceDTO);
        resourceService.addResource(resourceDTO);
    }

    /**
     * 修改指定资源。
     *
     * @param resourceId  资源 ID
     * @param resourceDTO 新的资源信息
     */
    @PatchMapping("/{resourceId}")
    @Operation(summary = "修改资源列表", description = "修改资源列表接口")
    public void updateResource(@PathVariable @Positive(message = "资源 ID 必须为正数") Long resourceId, @Valid @RequestBody ResourceDTO resourceDTO) {
        log.info("修改资源：{}", resourceDTO);
        resourceService.updateResource(resourceId, resourceDTO);
    }

    /**
     * 删除指定资源。
     *
     * @param resourceId 资源 ID
     */
    @DeleteMapping("/{resourceId}")
    @Operation(summary = "删除资源列表", description = "删除资源列表接口")
    public void deleteResource(@PathVariable @Positive(message = "资源 ID 必须为正数") Long resourceId) {
        log.info("删除资源：{}", resourceId);
        resourceService.deleteResource(resourceId);
    }

    /**
     * 为指定资源新增一个可预约时段。
     *
     * @param resourceId 资源 ID
     * @param slotDTO    时段信息，包含日期、开始时间和结束时间
     * @return 新增的时段
     */
    @PostMapping("/{resourceId}/slots")
    @Operation(summary = "预约资源时段")
    public ResourceSlotVO reserveResourceSlot(
            @PathVariable @Positive(message = "资源 ID 必须为正数") Long resourceId,
            @Valid @RequestBody ResourceSlotDTO slotDTO) {
        log.info("预约资源时段, resourceId: {}, slotDTO: {}", resourceId, slotDTO);
        return resourceSlotService.addResourceSlot(resourceId, slotDTO);
    }

    /**
     * 修改资源的启用状态。
     *
     * @param resourceId 资源 ID
     * @param status     目标状态，取值 ENABLED 或 DISABLED
     */
    @PatchMapping("/{resourceId}/status")
    @Operation(summary = "修改资源状态", description = "修改资源状态接口，status 为 ENABLED 或 DISABLED")
    public void changeResourceStatus(
            @PathVariable @Positive(message = "资源 ID 必须为正数") Long resourceId,
            @RequestParam @NotBlank(message = "资源状态不能为空") String status) {
        log.info("修改资源状态：{}，状态：{}", resourceId, status);
        resourceService.changeResourceStatus(resourceId, status);
    }
}