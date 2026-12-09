package com.github.acer20246.resourceflow.controller;

import com.github.acer20246.resourceflow.common.enums.ReservationStatus;
import com.github.acer20246.resourceflow.common.result.PageResult;
import com.github.acer20246.resourceflow.common.utils.SecurityUtils;
import com.github.acer20246.resourceflow.dto.ReservationCancelDTO;
import com.github.acer20246.resourceflow.dto.ReservationDTO;
import com.github.acer20246.resourceflow.dto.ReservationPageQueryDTO;
import com.github.acer20246.resourceflow.service.ReservationService;
import com.github.acer20246.resourceflow.vo.ReservationVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 预约接口（用户端）。
 *
 * <p>基础路径 {@code /api/reservations}，需要登录。用户 ID 与管理员身份均从 JWT 解析，
 * 普通用户只能操作自己的预约，管理员可查看和操作任意预约；创建接口依赖
 * {@code requestId} 做幂等，重复提交返回同一笔预约。</p>
 */
@Validated
@RestController
@RequestMapping("/api/reservations")
@Slf4j
@RequiredArgsConstructor
@Tag(name = "预约接口", description = "预约的创建、查询、取消与完成")
public class ReservationController {

    private final ReservationService reservationService;

    /**
     * 查询预约详情。
     *
     * @param reservationId 预约 ID
     * @return 预约详情；无权查看时由服务层拒绝
     */
    @Operation(summary = "查询预约详情")
    @GetMapping("/{reservationId}")
    public ReservationVO getReservationById(@PathVariable @Positive(message = "预约 ID 必须为正数") Long reservationId) {
        log.info("获取预约信息: {}", reservationId);
        return reservationService.getReservationById(
                reservationId, SecurityUtils.currentUserId(), SecurityUtils.isAdmin());
    }

    /**
     * 创建预约。
     *
     * @param reservationDTO 预约信息，需携带用于幂等的 requestId
     * @return 新建或幂等命中已存在的预约
     */
    @Operation(summary = "创建预约", description = "同一 requestId 重复提交返回同一笔预约；时段冲突返回 400")
    @PostMapping
    public ReservationVO createReservation(@Valid @RequestBody ReservationDTO reservationDTO) {
        log.info("创建预约: {}", reservationDTO);
        return reservationService.createReservation(SecurityUtils.currentUserId(), reservationDTO);
    }

    /**
     * 分页查询当前用户的预约。
     *
     * @param queryDTO 分页与状态等过滤条件
     * @return 当前用户的预约分页结果
     */
    @Operation(summary = "查询我的预约")
    @GetMapping("/my")
    public PageResult<ReservationVO> getMyReservations(@Valid ReservationPageQueryDTO queryDTO) {
        log.info("获取我的预约: {}", queryDTO);
        return reservationService.getMyReservations(SecurityUtils.currentUserId(), queryDTO);
    }

    /**
     * 取消预约。
     *
     * @param reservationId 预约 ID
     * @return 取消后的预约信息
     */
    @Operation(summary = "取消预约")
    @PostMapping("/{reservationId}")
    public ReservationVO cancelReservation(@PathVariable @Positive(message = "预约 ID 必须为正数") Long reservationId) {
        log.info("取消预约: {}", reservationId);
        return reservationService.cancelReservation(
                reservationId,
                SecurityUtils.currentUserId(),
                SecurityUtils.isAdmin());
    }

    /**
     * 完成预约，表示用户主动结束使用。
     *
     * @param reservationId 预约 ID
     * @return 完成后的预约信息
     */
    @Operation(summary = "完成预约", description = "用户主动结束使用；标记完成后名额不再回补")
    @PostMapping("/{reservationId}/complete")
    public ReservationVO completeReservation(@PathVariable @Positive(message = "预约 ID 必须为正数") Long reservationId) {
        log.info("完成预约: {}", reservationId);
        return reservationService.completeReservation(
                reservationId,
                SecurityUtils.currentUserId(),
                SecurityUtils.isAdmin());
    }

    /**
     * 签到预约，将预约标记为已签到。
     *
     * @param reservationId 预约 ID
     * @return 签到是否成功
     */
    @PostMapping("/{reservationId}/checkin")
    @Operation(summary = "签到预约", description = "用户签到，标记为已签到状态")
    public boolean checkInReservation(@PathVariable @Positive(message = "预约 ID 必须为正数") Long reservationId) {
        log.info("签到预约: {}", reservationId);
        return reservationService.checkInReservation(reservationId,SecurityUtils.currentUserId(),SecurityUtils.isAdmin());
    }
}
