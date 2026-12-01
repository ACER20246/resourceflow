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
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/waitlists")
@Tag(name = "等待列表", description = "等待列表相关接口")
@RequiredArgsConstructor
public class WaitlistController {

    private final WaitlistService waitlistService;

    @PostMapping
    @Operation(summary = "加入等待列表")
    public WaitlistVO joinWaitlist(@RequestBody WaitlistDTO item) {
        log.info("加入等待列表, item: {}", item);
        return waitlistService.joinWaitlist(item, SecurityUtils.currentUserId());
    }

    @GetMapping("/me")
    @Operation(summary = "获取我的等待列表")
    public PageResult<WaitListDetailVO> getMyWaitlists(WaitlistPageQueryDTO query) {
        log.info("获取我的等待列表, query: {}", query);
        return waitlistService.getMyWaitlists(query, SecurityUtils.currentUserId());
    }

    @GetMapping("/{waitlistId}")
    @Operation(summary = "获取等待详情")
    public WaitListDetailVO getWaitlistDetails(@PathVariable Long waitlistId) {
        log.info("获取等待详情, waitlistId: {}", waitlistId);
        return waitlistService.getWaitlistDetails(waitlistId, SecurityUtils.currentUserId());
    }

    @PatchMapping("/{waitlistId}/cancel")
    @Operation(summary = "取消等待")
    public void cancelWaitlist(@PathVariable Long waitlistId) {
        log.info("取消等待, waitlistId: {}", waitlistId);
        waitlistService.cancelWaitlist(waitlistId, SecurityUtils.currentUserId());
    }

}
