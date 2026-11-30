package com.github.acer20246.resourceflow.controller.admin;
import com.github.acer20246.resourceflow.common.enums.Status;
import com.github.acer20246.resourceflow.service.ResourceSlotService;
import com.github.acer20246.resourceflow.vo.ResourceSlotVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

@Slf4j
@RestController
@RequestMapping("/api/admin/slots")
@Tag(name = "管理员-资源时段接口", description = "管理员资源维护相关操作")
@RequiredArgsConstructor
public class AdminSlotController {
    private final ResourceSlotService resourceSlotService;

    @PatchMapping("/{slotId}/status")
    @Operation(summary = "修改资源时段状态", description = "修改资源时段状态接口，status 为 ENABLED 或 DISABLED")
    public ResourceSlotVO changeSlotStatus(@PathVariable Long slotId, @RequestParam Status status) {
        log.info("修改资源时段状态：{}，状态：{}", slotId, status);
        return resourceSlotService.changeStatus(slotId, status);
    }

}
