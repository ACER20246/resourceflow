package com.github.acer20246.resourceflow.controller;

import com.github.acer20246.resourceflow.common.annotation.AuditLog;
import com.github.acer20246.resourceflow.common.result.PageResult;
import com.github.acer20246.resourceflow.common.utils.SecurityUtils;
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
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 预约接口（用户端）。
 *
 * <p>提供 {@code /api/reservations} 下的预约创建、本人预约查询、详情查看、取消、完成与签到能力。
 * 普通用户只能操作本人预约，管理员访问这些接口时可按管理员权限处理。</p>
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
     * 查询指定预约的详情。
     *
     * @param reservationId 预约 ID，必须为正数
     * @return 预约详情，包含资源、时段和签到信息
     */
    @Operation(summary = "查询预约详情")
    @GetMapping("/{reservationId}")
    public ReservationVO getReservationById(@PathVariable @Positive(message = "预约 ID 必须为正数") Long reservationId) {
        log.info("获取预约信息: {}", reservationId);
        return reservationService.getReservationById(reservationId, SecurityUtils.currentUserId(), SecurityUtils.isAdmin());
    }

    /**
     * 为当前用户创建预约。
     *
     * <p>同一 {@code requestId} 重试返回同一笔预约；Redis 仅作前置削峰与幂等加速，
     * 数据库负责最终的冲突与名额校验。</p>
     *
     * @param reservationDTO 预约请求，包含研修室、时段、请求 ID 和备注
     * @return 新建或幂等命中的预约详情
     */
    @Operation(summary = "创建预约", description = "同一 requestId 重复提交返回同一笔预约；时段冲突返回 400")
    @AuditLog(module = "RESERVATION", operation = "CREATE", targetType = "RESERVATION", targetId = "#result?.reservationId")
    @PostMapping
    public ReservationVO createReservation(@Valid @RequestBody ReservationDTO reservationDTO) {
        log.info("创建预约: {}", reservationDTO);
        return reservationService.createReservation(SecurityUtils.currentUserId(), reservationDTO);
    }

    /**
     * 分页查询当前用户的预约，并填充签到相关展示字段。
     *
     * @param queryDTO 分页、状态、资源名称及日期范围筛选条件
     * @return 当前用户的预约分页结果
     */
    @Operation(summary = "查询我的预约")
    @GetMapping("/my")
    public PageResult<ReservationVO> getMyReservations(@Valid ReservationPageQueryDTO queryDTO) {
        log.info("获取我的预约: {}", queryDTO);
        return reservationService.getMyReservations(SecurityUtils.currentUserId(), queryDTO);
    }

    /**
     * 取消指定预约，成功后回补时段名额并尝试递补候补用户。
     *
     * @param reservationId 预约 ID，必须为正数
     * @return 取消后的预约详情
     */
    @Operation(summary = "取消预约")
    @AuditLog(module = "RESERVATION", operation = "CANCEL", targetType = "RESERVATION", targetId = "#reservationId")
    @PostMapping("/{reservationId}")
    public ReservationVO cancelReservation(@PathVariable @Positive(message = "预约 ID 必须为正数") Long reservationId) {
        log.info("取消预约: {}", reservationId);
        return reservationService.cancelReservation(
                reservationId,
                SecurityUtils.currentUserId(),
                SecurityUtils.isAdmin());
    }

    /**
     * 主动完成预约，表示用户已结束使用。
     *
     * <p>普通用户必须已签到，且当前时间处于时段范围内；完成后名额不再回补。</p>
     *
     * @param reservationId 预约 ID，必须为正数
     * @return 完成后的预约详情
     */
    @Operation(summary = "完成预约", description = "用户主动结束使用；标记完成后名额不再回补")
    @AuditLog(module = "RESERVATION", operation = "COMPLETE", targetType = "RESERVATION", targetId = "#reservationId")
    @PostMapping("/{reservationId}/complete")
    public ReservationVO completeReservation(@PathVariable @Positive(message = "预约 ID 必须为正数") Long reservationId) {
        log.info("完成预约: {}", reservationId);
        return reservationService.completeReservation(
                reservationId,
                SecurityUtils.currentUserId(),
                SecurityUtils.isAdmin());
    }

    /**
     * 为指定预约确认签到。
     *
     * <p>仅未签到的 {@code CONFIRMED} 预约可在时段开始后、签到宽限期截止前签到。</p>
     *
     * @param reservationId 预约 ID，必须为正数
     * @return 签到成功返回 {@code true}
     */
    @PostMapping("/{reservationId}/checkin")
    @Operation(summary = "签到预约", description = "用户签到，标记为已签到状态")
    @AuditLog(module = "RESERVATION", operation = "CHECK_IN", targetType = "RESERVATION", targetId = "#reservationId")
    public boolean checkInReservation(@PathVariable @Positive(message = "预约 ID 必须为正数") Long reservationId) {
        log.info("签到预约: {}", reservationId);
        return reservationService.checkInReservation(reservationId,SecurityUtils.currentUserId(),SecurityUtils.isAdmin());
    }
}
