package com.github.acer20246.resourceflow.controller.admin;
import com.github.acer20246.resourceflow.common.enums.Status;
import com.github.acer20246.resourceflow.service.ResourceSlotService;
import com.github.acer20246.resourceflow.vo.ResourceSlotVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * 管理员资源时段接口。
 *
 * <p>基础路径 {@code /api/admin/slots}，由安全配置限制为 ADMIN 角色，
 * 用于启用或禁用单个时段。</p>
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
     * 修改指定时段的状态。
     *
     * @param slotId 时段 ID
     * @param status 目标状态，取值 ENABLED 或 DISABLED
     * @return 修改后的时段
     */
    @PatchMapping("/{slotId}/status")
    @Operation(summary = "修改资源时段状态", description = "修改资源时段状态接口，status 为 ENABLED 或 DISABLED")
    public ResourceSlotVO changeSlotStatus(
            @PathVariable @Positive(message = "时段 ID 必须为正数") Long slotId,
            @RequestParam Status status) {
        log.info("修改资源时段状态：{}，状态：{}", slotId, status);
        return resourceSlotService.changeStatus(slotId, status);
    }

}
