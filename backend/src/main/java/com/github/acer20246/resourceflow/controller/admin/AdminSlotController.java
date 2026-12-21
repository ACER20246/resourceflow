package com.github.acer20246.resourceflow.controller.admin;
import com.github.acer20246.resourceflow.common.annotation.AuditLog;
import com.github.acer20246.resourceflow.common.enums.Status;
import com.github.acer20246.resourceflow.service.ResourceSlotService;
import com.github.acer20246.resourceflow.vo.ResourceSlotVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;

/**
 * 管理员资源时段接口。
 *
 * <p>提供 {@code /api/admin/slots} 下的时段启停用与按配置模板批量补齐时段能力。</p>
 */
@Validated
@Slf4j
@RestController
@RequestMapping("/api/admin/slots")
@Tag(name = "管理员-资源时段接口", description = "管理员资源维护相关操作")
@RequiredArgsConstructor
public class AdminSlotController {
    private final ResourceSlotService resourceSlotService;

    /**
     * 修改指定时段的启用状态。
     *
     * <p>启用时根据当前占用情况恢复为 {@code AVAILABLE} 或 {@code FULL}，并通过版本号防止并发覆盖。</p>
     *
     * @param slotId 时段 ID，必须为正数
     * @param status 目标启停状态，{@code ENABLED} 或 {@code DISABLED}
     * @return 更新后的时段视图；状态未变化时返回当前视图
     */
    @PatchMapping("/{slotId}/status")
    @Operation(summary = "修改资源时段状态", description = "修改资源时段状态接口，status 为 ENABLED 或 DISABLED")
    @AuditLog(module = "RESOURCE_SLOT", operation = "CHANGE_STATUS", targetType = "RESOURCE_SLOT", targetId = "#slotId")
    public ResourceSlotVO changeSlotStatus(
            @PathVariable @Positive(message = "时段 ID 必须为正数") Long slotId,
            @RequestParam Status status) {
        log.info("修改资源时段状态：{}，状态：{}", slotId, status);
        return resourceSlotService.changeStatus(slotId, status);
    }

    /**
     * 按配置模板为所有已启用研修室幂等补齐指定日期窗口内的时段。
     *
     * @param startDate 窗口开始日期；缺省时使用今天
     * @param endDate 窗口结束日期；缺省时使用配置的默认未来窗口结束日期
     * @return 本次实际新增的时段数量
     */
    @PostMapping("/generate")
    @Operation(summary = "批量生成资源时段", description = "幂等补齐指定日期窗口内缺失的时段，日期缺省时使用默认未来窗口")
    @AuditLog(module = "RESOURCE_SLOT", operation = "BATCH_CREATE", targetType = "RESOURCE_SLOT")
    public int generateSlots(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        log.info("管理员手动触发生成资源时段: startDate={}, endDate={}", startDate, endDate);
        return resourceSlotService.generateResourceSlots(startDate, endDate);
    }

}
