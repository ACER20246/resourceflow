package com.github.acer20246.resourceflow.controller.admin;

import com.github.acer20246.resourceflow.common.enums.ReservationStatus;
import com.github.acer20246.resourceflow.common.result.PageResult;
import com.github.acer20246.resourceflow.common.utils.SecurityUtils;
import com.github.acer20246.resourceflow.dto.ReservationAdminQueryDTO;
import com.github.acer20246.resourceflow.dto.ReservationCancelDTO;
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
 * 管理员预约管理接口。
 *
 * <p>基础路径 {@code /api/admin/reservations}，由 SecurityConfig 限制为 ADMIN 角色。
 * 管理员可查看全部预约、代签到、取消，并按状态机流转预约状态，非法流转返回 400。</p>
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
     * 按状态机修改预约状态。
     *
     * @param reservationId 预约 ID
     * @param status        目标状态
     * @return 修改后的预约
     */
    @Operation(summary = "修改预约状态", description = "按状态机流转，非法流转返回 400")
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
     * 管理员取消指定预约。
     *
     * @param reservationId 预约 ID
     * @return 取消后的预约
     */
    @Operation(summary = "管理员取消预约")
    @PostMapping("/{reservationId}/cancel")
    public ReservationVO cancel(@PathVariable @Positive(message = "预约 ID 必须为正数") Long reservationId) {
        log.info("管理员取消预约: {}", reservationId);
        return reservationService.cancelReservation(
                reservationId,
                SecurityUtils.currentUserId(),
                true);
    }

    /**
     * 管理员代替用户签到。
     *
     * @param reservationId 预约 ID
     * @return 签到是否成功
     */
    @Operation(summary = "管理员代签到预约")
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
     * 分页查询全部预约。
     *
     * @param queryDTO 分页与过滤条件，可按状态、学号、创建时间区间筛选
     * @return 预约分页结果
     */
    @Operation(summary = "管理员分页查询预约列表", description = "支持按状态、学号和创建时间区间过滤")
    @GetMapping
    public PageResult<ReservationVO> listReservations(@Valid ReservationAdminQueryDTO queryDTO) {
        log.info("管理员查询预约列表: {}", queryDTO);
        return reservationService.getReservationsForAdmin(queryDTO);
    }

    /**
     * 查询指定预约的详情。
     *
     * @param reservationId 预约 ID
     * @return 预约详情
     */
    @Operation(summary = "管理员查询预约详情")
    @GetMapping("/{reservationId}")
    public ReservationVO getReservation(@PathVariable @Positive(message = "预约 ID 必须为正数") Long reservationId) {
        log.info("管理员查询预约: {}", reservationId);
        return reservationService.getReservationById(reservationId, SecurityUtils.currentUserId(), true);
    }
}