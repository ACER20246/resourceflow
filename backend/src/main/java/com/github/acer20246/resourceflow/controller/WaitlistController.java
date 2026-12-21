package com.github.acer20246.resourceflow.controller;

import com.github.acer20246.resourceflow.common.annotation.AuditLog;
import com.github.acer20246.resourceflow.common.result.PageResult;
import com.github.acer20246.resourceflow.common.utils.SecurityUtils;
import com.github.acer20246.resourceflow.dto.WaitlistDTO;
import com.github.acer20246.resourceflow.dto.WaitlistPageQueryDTO;
import com.github.acer20246.resourceflow.service.WaitlistService;
import com.github.acer20246.resourceflow.vo.WaitListDetailVO;
import com.github.acer20246.resourceflow.vo.WaitlistVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * 候补等待接口（用户端）。
 *
 * <p>提供 {@code /api/waitlists} 下的候补入队、本人候补查询与取消能力；写操作和详情查询均限定为当前登录用户。</p>
 */
@Validated
@Slf4j
@RestController
@RequestMapping("/api/waitlists")
@Tag(name = "等待列表", description = "等待列表相关接口")
@RequiredArgsConstructor
public class WaitlistController {

    private final WaitlistService waitlistService;

    /**
     * 将当前用户加入指定已满时段的候补队列。
     *
     * @param item 候补请求，包含时段 ID 和幂等请求 ID
     * @return 新建或幂等命中的候补视图，包含状态与队列序号
     */
    @PostMapping
    @Operation(summary = "加入等待列表")
    @AuditLog(module = "WAITLIST", operation = "JOIN", targetType = "WAITLIST", targetId = "#result?.waitlistId")
    public WaitlistVO joinWaitlist(@Valid @RequestBody WaitlistDTO item) {
        log.info("加入等待列表, item: {}", item);
        return waitlistService.joinWaitlist(item, SecurityUtils.currentUserId());
    }

    /**
     * 分页查询当前用户的候补记录。
     *
     * @param query 分页、状态、资源名称及日期范围筛选条件
     * @return 当前用户的候补详情分页结果
     */
    @GetMapping("/me")
    @Operation(summary = "获取我的等待列表")
    public PageResult<WaitListDetailVO> getMyWaitlists(@Valid WaitlistPageQueryDTO query) {
        log.info("获取我的等待列表, query: {}", query);
        return waitlistService.getMyWaitlists(query, SecurityUtils.currentUserId());
    }

    /**
     * 查询当前用户的一条候补记录详情。
     *
     * @param waitlistId 候补记录 ID，必须为正数
     * @return 关联时段与研修室信息的候补详情
     */
    @GetMapping("/{waitlistId}")
    @Operation(summary = "获取等待详情")
    public WaitListDetailVO getWaitlistDetails(@PathVariable @Positive(message = "候补记录 ID 必须为正数") Long waitlistId) {
        log.info("获取等待详情, waitlistId: {}", waitlistId);
        return waitlistService.getWaitlistDetails(waitlistId, SecurityUtils.currentUserId());
    }

    /**
     * 取消当前用户的一条 {@code WAITING} 候补，并释放其活跃候补占位。
     *
     * @param waitlistId 候补记录 ID，必须为正数
     */
    @PatchMapping("/{waitlistId}/cancel")
    @Operation(summary = "取消等待")
    @AuditLog(module = "WAITLIST", operation = "CANCEL", targetType = "WAITLIST", targetId = "#waitlistId")
    public void cancelWaitlist(@PathVariable @Positive(message = "候补记录 ID 必须为正数") Long waitlistId) {
        log.info("取消等待, waitlistId: {}", waitlistId);
        waitlistService.cancelWaitlist(waitlistId, SecurityUtils.currentUserId());
    }

}
