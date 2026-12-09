package com.github.acer20246.resourceflow.controller;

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

import java.util.List;

/**
 * 候补等待接口（用户端）。
 *
 * <p>基础路径 {@code /api/waitlists}，需要登录。用户只能加入、查看和取消
 * 自己的候补记录，当前用户 ID 从登录状态获取。</p>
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
     * 加入某个时段的候补队列。
     *
     * @param item 候补信息，包含时段等字段
     * @return 新建的候补记录
     */
    @PostMapping
    @Operation(summary = "加入等待列表")
    public WaitlistVO joinWaitlist(@Valid @RequestBody WaitlistDTO item) {
        log.info("加入等待列表, item: {}", item);
        return waitlistService.joinWaitlist(item, SecurityUtils.currentUserId());
    }

    /**
     * 分页查询当前用户的候补记录。
     *
     * @param query 分页与状态等过滤条件
     * @return 当前用户的候补分页结果
     */
    @GetMapping("/me")
    @Operation(summary = "获取我的等待列表")
    public PageResult<WaitListDetailVO> getMyWaitlists(@Valid WaitlistPageQueryDTO query) {
        log.info("获取我的等待列表, query: {}", query);
        return waitlistService.getMyWaitlists(query, SecurityUtils.currentUserId());
    }

    /**
     * 查询单条候补记录的详情。
     *
     * @param waitlistId 候补记录 ID
     * @return 候补详情
     */
    @GetMapping("/{waitlistId}")
    @Operation(summary = "获取等待详情")
    public WaitListDetailVO getWaitlistDetails(@PathVariable @Positive(message = "候补记录 ID 必须为正数") Long waitlistId) {
        log.info("获取等待详情, waitlistId: {}", waitlistId);
        return waitlistService.getWaitlistDetails(waitlistId, SecurityUtils.currentUserId());
    }

    /**
     * 取消当前用户的候补。
     *
     * @param waitlistId 候补记录 ID
     */
    @PatchMapping("/{waitlistId}/cancel")
    @Operation(summary = "取消等待")
    public void cancelWaitlist(@PathVariable @Positive(message = "候补记录 ID 必须为正数") Long waitlistId) {
        log.info("取消等待, waitlistId: {}", waitlistId);
        waitlistService.cancelWaitlist(waitlistId, SecurityUtils.currentUserId());
    }

}
