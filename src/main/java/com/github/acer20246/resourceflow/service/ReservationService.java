package com.github.acer20246.resourceflow.service;

import com.github.acer20246.resourceflow.common.enums.ReservationStatus;
import com.github.acer20246.resourceflow.common.result.PageResult;
import com.github.acer20246.resourceflow.dto.ReservationAdminQueryDTO;
import com.github.acer20246.resourceflow.dto.ReservationDTO;
import com.github.acer20246.resourceflow.dto.ReservationPageQueryDTO;
import com.github.acer20246.resourceflow.vo.ReservationVO;

/**
 * 预约服务：提供预约的创建、查询、取消、状态流转与定时收敛能力。
 *
 * <p>创建预约依次经过幂等校验、时段与时间重叠校验、原子扣减名额和落库，扣减依赖数据库条件更新，避免超卖。
 * 状态变更统一受状态机约束；取消、过期等释放名额的流转会回补名额并尝试递补候补。</p>
 */
public interface ReservationService {

    /**
     * 查询预约详情。普通用户只能查看自己的预约，管理员可查看全部。
     *
     * @param reservationId 预约 ID
     * @param operatorId    操作人 ID
     * @param admin         是否为管理员
     * @return 预约详情
     */
    ReservationVO getReservationById(Long reservationId, Long operatorId, boolean admin);

    /**
     * 创建预约：幂等校验 -> 锁时段行与用户行 -> 时段校验 -> 时间重叠校验 -> 原子扣减名额 -> 落库。
     *
     * <p>同一 requestId 重试会直接返回首次结果；名额由数据库条件更新保证不超卖。</p>
     *
     * @param userId 预约用户 ID
     * @param dto    创建预约请求
     * @return 创建或幂等命中的预约详情
     */
    ReservationVO createReservation(Long userId, ReservationDTO dto);

    /**
     * 分页查询当前用户的预约。
     *
     * @param userId   当前用户 ID
     * @param queryDTO 分页与筛选条件，可为空
     * @return 预约分页结果
     */
    PageResult<ReservationVO> getMyReservations(Long userId, ReservationPageQueryDTO queryDTO);

    /**
     * 管理员分页查询全部预约，可按状态、学号和创建时间区间过滤。
     *
     * @param queryDTO 分页与筛选条件，可为空
     * @return 预约分页结果
     */
    PageResult<ReservationVO> getReservationsForAdmin(ReservationAdminQueryDTO queryDTO);

    /**
     * 取消预约。普通用户只能取消自己的预约，仅未签到且未开始的 CONFIRMED 预约可取消。
     *
     * @param reservationId 预约 ID
     * @param operatorId    操作人 ID
     * @param admin         是否为管理员
     * @return 取消后的预约详情
     */
    ReservationVO cancelReservation(Long reservationId, Long operatorId, boolean admin);

    /**
     * 按状态机修改预约状态，供用户端与管理员端复用。
     *
     * @param reservationId 预约 ID
     * @param targetStatus  目标状态
     * @param operatorId    操作人 ID
     * @param admin         是否为管理员
     * @return 修改后的预约详情
     */
    ReservationVO changeStatus(Long reservationId, ReservationStatus targetStatus, Long operatorId, boolean admin);

    /**
     * 将已结束的 CONFIRMED 预约批量置为 COMPLETED。
     *
     * @return 处理条数
     */
    int completeFinishedReservations();

    /**
     * 确认到场，只有 CONFIRMED 且尚未签到的预约可以签到。
     *
     * <p>签到需在时段开始后、宽限期截止前完成。</p>
     *
     * @param reservationId 预约 ID
     * @param operatorId    操作人 ID
     * @param admin         是否为管理员
     * @return true 表示签到成功
     */
    boolean checkInReservation(Long reservationId, Long operatorId, boolean admin);

    /**
     * 将超过签到宽限期的未签到预约批量置为 EXPIRED，并回补名额。
     *
     * @return 处理条数
     */
    int expireUnCheckedInReservations();

    /**
     * 完成预约，用户主动结束使用；完成后名额不再回补。
     *
     * @param reservationId 预约 ID
     * @param aLong         操作人 ID
     * @param admin         是否为管理员
     * @return 完成后的预约详情
     */
    ReservationVO completeReservation(Long reservationId, Long aLong, boolean admin);

    /**
     * 判断用户是否已在该时段拥有 CONFIRMED 预约。
     *
     * @param userId 用户 ID
     * @param slotId 时间段 ID
     * @return true 表示已存在有效预约
     */
    boolean isUserInReservation(Long userId, Long slotId);
}