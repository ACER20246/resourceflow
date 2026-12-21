package com.github.acer20246.resourceflow.controller.admin;

import com.github.acer20246.resourceflow.common.annotation.AuditLog;
import com.github.acer20246.resourceflow.common.enums.ReservationStatus;
import com.github.acer20246.resourceflow.common.result.PageResult;
import com.github.acer20246.resourceflow.common.utils.SecurityUtils;
import com.github.acer20246.resourceflow.dto.ReservationAdminQueryDTO;
import com.github.acer20246.resourceflow.service.ReservationService;
import com.github.acer20246.resourceflow.vo.ReservationVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * 管理员预约管理接口（{@code EXPIRED} 仅由系统超时自动收敛）。
 *
 * <p>提供 {@code /api/admin/reservations} 下的全量预约查询、详情查看、状态流转、取消与代签到能力。
 * 管理员可处理任意用户的预约，但手动状态流转仍受预约状态机和时段约束。</p>
 */
@Validated
@RestController
@RequestMapping("/api/admin/reservations")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "管理员-预约接口", description = "管理员查询与流转预约状态")
public class AdminReservationController {

    private final ReservationService reservationService;

    /**
     * 按预约状态机修改指定预约状态。
     *
     * <p>手动流转仅支持 {@code CANCELLED} 和 {@code COMPLETED}；
     * {@code EXPIRED} 由系统超时任务自动收敛。</p>
     *
     * @param reservationId 预约 ID，必须为正数
     * @param status 目标预约状态
     * @return 状态流转后的预约详情
     */
    @Operation(summary = "修改预约状态", description = "仅支持手动流转为 CANCELLED 或 COMPLETED，EXPIRED 由系统超时定时收敛")
    @AuditLog(module = "RESERVATION", operation = "CHANGE_STATUS", targetType = "RESERVATION", targetId = "#reservationId")
    @PatchMapping("/{reservationId}/status")
    public ReservationVO changeStatus(
            @PathVariable @Positive(message = "预约 ID 必须为正数") Long reservationId,
            @RequestParam ReservationStatus status) {
        log.info("管理员修改预约状态: {}, target: {}", reservationId, status);
        return reservationService.changeStatus(
                reservationId,
                status,
                SecurityUtils.currentUserId(),
                true);
    }

    /**
     * 管理员取消任意用户的预约，成功后回补名额并尝试递补候补用户。
     *
     * @param reservationId 预约 ID，必须为正数
     * @return 取消后的预约详情
     */
    @Operation(summary = "管理员取消预约")
    @AuditLog(module = "RESERVATION", operation = "CANCEL", targetType = "RESERVATION", targetId = "#reservationId")
    @PostMapping("/{reservationId}/cancel")
    public ReservationVO cancel(@PathVariable @Positive(message = "预约 ID 必须为正数") Long reservationId) {
        log.info("管理员取消预约: {}", reservationId);
        return reservationService.cancelReservation(
                reservationId,
                SecurityUtils.currentUserId(),
                true);
    }

    /**
     * 管理员为指定预约代签到。
     *
     * @param reservationId 预约 ID，必须为正数
     * @return 签到成功返回 {@code true}
     */
    @Operation(summary = "管理员代签到预约")
    @AuditLog(module = "RESERVATION", operation = "CHECK_IN", targetType = "RESERVATION", targetId = "#reservationId")
    @PatchMapping("/{reservationId}/check-in")
    public boolean checkIn(@PathVariable @Positive(message = "预约 ID 必须为正数") Long reservationId) {
        log.info("管理员签到预约: {}", reservationId);
        return reservationService.checkInReservation(
                reservationId,
                SecurityUtils.currentUserId(),
                true
        );
    }
    /**
     * 分页查询全部预约，并填充签到相关展示字段。
     *
     * @param queryDTO 分页、状态、资源名称、学号及日期范围筛选条件
     * @return 预约详情分页结果
     */
    @Operation(summary = "管理员分页查询预约列表", description = "支持按状态、学号和创建时间区间过滤")
    @GetMapping
    public PageResult<ReservationVO> listReservations(@Valid ReservationAdminQueryDTO queryDTO) {
        log.info("管理员查询预约列表: {}", queryDTO);
        return reservationService.getReservationsForAdmin(queryDTO);
    }

    /**
     * 管理员查询任意用户的预约详情。
     *
     * @param reservationId 预约 ID，必须为正数
     * @return 预约详情，包含资源、时段和签到信息
     */
    @Operation(summary = "管理员查询预约详情")
    @GetMapping("/{reservationId}")
    public ReservationVO getReservation(@PathVariable @Positive(message = "预约 ID 必须为正数") Long reservationId) {
        log.info("管理员查询预约: {}", reservationId);
        return reservationService.getReservationById(reservationId, SecurityUtils.currentUserId(), true);
    }
}