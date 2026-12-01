package com.github.acer20246.resourceflow.service;

import com.github.acer20246.resourceflow.common.enums.ReservationStatus;
import com.github.acer20246.resourceflow.common.result.PageResult;
import com.github.acer20246.resourceflow.dto.ReservationAdminQueryDTO;
import com.github.acer20246.resourceflow.dto.ReservationDTO;
import com.github.acer20246.resourceflow.dto.ReservationPageQueryDTO;
import com.github.acer20246.resourceflow.vo.ReservationVO;

public interface ReservationService {

    /**
     * 查询预约详情。普通用户只能查看自己的预约。
     *
     * @param reservationId 预约 ID
     * @param operatorId    操作人 ID
     * @param admin         是否为管理员
     */
    ReservationVO getReservationById(Long reservationId, Long operatorId, boolean admin);

    /**
     * 创建预约：幂等校验 -> 锁用户 -> 时段校验 -> 时间重叠校验 -> 原子扣减名额 -> 落库。
     *
     * @param userId 预约用户 ID
     * @param dto    创建预约请求
     */
    ReservationVO createReservation(Long userId, ReservationDTO dto);

    /**
     * 分页查询当前用户的预约。
     */
    PageResult<ReservationVO> getMyReservations(Long userId, ReservationPageQueryDTO queryDTO);

    /**
     * 管理员分页查询全部预约，可按状态、学号和创建时间区间过滤。
     */
    PageResult<ReservationVO> getReservationsForAdmin(ReservationAdminQueryDTO queryDTO);

    /**
     * 取消预约。普通用户只能取消自己的预约。
     *
     * @param reservationId 预约 ID
     * @param operatorId    操作人 ID
     * @param admin         是否为管理员
     */
    ReservationVO cancelReservation(Long reservationId, Long operatorId, boolean admin);

    /**
     * 按状态机修改预约状态，供用户端与管理员端复用。
     *
     * @param reservationId 预约 ID
     * @param targetStatus  目标状态
     * @param operatorId    操作人 ID
     * @param admin         是否为管理员
     */
    ReservationVO changeStatus(Long reservationId, ReservationStatus targetStatus, Long operatorId, boolean admin);

    /**
     * 将已结束的 CONFIRMED 预约批量置为 COMPLETED。
     * @return 处理条数
     */
    int completeFinishedReservations();


    /**
     * 管理员端确认到场，只有 CONFIRMED 状态的预约可以被确认到场。
     * @param reservationId 预约 ID
     * @param operatorId   操作人 ID
     * @param admin     是否为管理员
     * @return true 表示成功，false 表示失败
     */
    boolean checkInReservation(Long reservationId, Long operatorId, boolean admin);

    /**
     * 将超过预约开始时间的未签到预约批量置为 EXPIRED。
     *
     * @return 处理条数
     */
    int expireUnCheckedInReservations();

    /**
     * 完成预约，用户主动结束使用；标记完成后名额不再回补。
     */
    ReservationVO completeReservation(Long reservationId, Long aLong, boolean admin);

    /**
     * 检查用户是否已经在该时间段的预约列表
     * @return true 如果用户已经在预约列表中，false 否则
     */
    boolean isUserInReservation(Long userId, Long slotId);
}
