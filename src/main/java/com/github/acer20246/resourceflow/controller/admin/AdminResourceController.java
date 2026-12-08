package com.github.acer20246.resourceflow.controller.admin;

import com.github.acer20246.resourceflow.dto.ResourceDTO;
import com.github.acer20246.resourceflow.dto.ResourceSlotDTO;
import com.github.acer20246.resourceflow.service.ResourceService;
import com.github.acer20246.resourceflow.service.ResourceSlotService;
import com.github.acer20246.resourceflow.vo.ResourceSlotVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

@Slf4j
@RestController
@RequestMapping("/api/admin/resources")
@Tag(name = "管理员-资源接口", description = "管理员资源维护相关操作")
@RequiredArgsConstructor
public class AdminResourceController {
    private final ResourceService resourceService;
    private final ResourceSlotService resourceSlotService;

    @PostMapping
    @Operation(summary = "新增资源列表", description = "新增资源列表接口")
    public void addResource(@RequestBody ResourceDTO resourceDTO) {
        log.info("新增资源：{}", resourceDTO);
        resourceService.addResource(resourceDTO);
    }

    @PatchMapping("/{resourceId}")
    @Operation(summary = "修改资源列表", description = "修改资源列表接口")
    public void updateResource(@PathVariable Long resourceId, @RequestBody ResourceDTO resourceDTO) {
        log.info("修改资源：{}", resourceDTO);
        resourceService.updateResource(resourceId, resourceDTO);
    }

    @DeleteMapping("/{resourceId}")
    @Operation(summary = "删除资源列表", description = "删除资源列表接口")
    public void deleteResource(@PathVariable Long resourceId) {
        log.info("删除资源：{}", resourceId);
        resourceService.deleteResource(resourceId);
    }
    @PostMapping("/{resourceId}/slots")
    @Operation(summary = "预约资源时段")
    public ResourceSlotVO reserveResourceSlot(@PathVariable Long resourceId, @RequestBody ResourceSlotDTO slotDTO) {
        log.info("预约资源时段, resourceId: {}, slotDTO: {}", resourceId, slotDTO);
        return resourceSlotService.addResourceSlot(resourceId, slotDTO);
    }
    @PatchMapping("/{resourceId}/status")
    @Operation(summary = "修改资源状态", description = "修改资源状态接口，status 为 ENABLED 或 DISABLED")
    public void changeResourceStatus(@PathVariable Long resourceId, @RequestParam String status) {
        log.info("修改资源状态：{}，状态：{}", resourceId, status);
        resourceService.changeResourceStatus(resourceId, status);
    }
}