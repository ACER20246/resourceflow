package com.github.acer20246.resourceflow.controller.admin;

import com.github.acer20246.resourceflow.common.result.PageResult;
import com.github.acer20246.resourceflow.dto.WaitlistAdminQueryDTO;
import com.github.acer20246.resourceflow.service.WaitlistService;
import com.github.acer20246.resourceflow.vo.WaitListDetailVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 管理员候补管理接口。
 *
 * <p>基础路径 {@code /api/admin/waitlists}，由 SecurityConfig 限制为 ADMIN 角色，
 * 用于查询全部候补记录并取消指定候补。</p>
 */
@Validated
@Slf4j
@RestController
@RequestMapping("/api/admin/waitlists")
@Tag(name = "管理员-候补接口", description = "管理员查询候补队列")
@RequiredArgsConstructor
public class AdminWaitlistController {

    private final WaitlistService waitlistService;

    /**
     * 分页查询全部候补记录。
     *
     * @param queryDTO 分页与过滤条件，可按状态、学号、创建时间区间筛选
     * @return 候补分页结果
     */
    @Operation(summary = "管理员分页查询候补列表", description = "支持按状态、学号和创建时间区间过滤")
    @GetMapping
    public PageResult<WaitListDetailVO> listWaitlists(@Valid WaitlistAdminQueryDTO queryDTO) {
        log.info("管理员查询候补列表: {}", queryDTO);
        return waitlistService.getWaitlistsForAdmin(queryDTO);
    }

    /**
     * 管理员取消指定候补记录。
     *
     * @param waitlistId 候补记录 ID
     */
    @Operation(summary = "管理员取消候补", description = "仅允许取消 WAITING 状态的候补记录")
    @PatchMapping("/{waitlistId}/cancel")
    public void cancel(@PathVariable @Positive(message = "候补记录 ID 必须为正数") Long waitlistId) {
        log.info("管理员取消候补: waitlistId={}", waitlistId);
        waitlistService.cancelWaitlistForAdmin(waitlistId);
    }
}