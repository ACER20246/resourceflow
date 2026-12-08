package com.github.acer20246.resourceflow.controller.admin;

import com.github.acer20246.resourceflow.common.result.PageResult;
import com.github.acer20246.resourceflow.dto.WaitlistAdminQueryDTO;
import com.github.acer20246.resourceflow.service.WaitlistService;
import com.github.acer20246.resourceflow.vo.WaitListDetailVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 管理员候补接口。
 *
 * <p>路径以 {@code /api/admin/**} 开头，由 SecurityConfig 限制为 ADMIN 角色。</p>
 */
@Slf4j
@RestController
@RequestMapping("/api/admin/waitlists")
@Tag(name = "管理员-候补接口", description = "管理员查询候补队列")
@RequiredArgsConstructor
public class AdminWaitlistController {

    private final WaitlistService waitlistService;

    @Operation(summary = "管理员分页查询候补列表", description = "支持按状态、学号和创建时间区间过滤")
    @GetMapping
    public PageResult<WaitListDetailVO> listWaitlists(WaitlistAdminQueryDTO queryDTO) {
        log.info("管理员查询候补列表: {}", queryDTO);
        return waitlistService.getWaitlistsForAdmin(queryDTO);
    }

    @Operation(summary = "管理员取消候补", description = "仅允许取消 WAITING 状态的候补记录")
    @PatchMapping("/{waitlistId}/cancel")
    public void cancel(@PathVariable Long waitlistId) {
        log.info("管理员取消候补: waitlistId={}", waitlistId);
        waitlistService.cancelWaitlistForAdmin(waitlistId);
    }
}