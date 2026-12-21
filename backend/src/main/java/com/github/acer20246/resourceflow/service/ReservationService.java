package com.github.acer20246.resourceflow.service;

import com.github.acer20246.resourceflow.common.enums.ReservationStatus;
import com.github.acer20246.resourceflow.common.result.PageResult;
import com.github.acer20246.resourceflow.dto.ReservationAdminQueryDTO;
import com.github.acer20246.resourceflow.dto.ReservationDTO;
import com.github.acer20246.resourceflow.dto.ReservationPageQueryDTO;
import com.github.acer20246.resourceflow.vo.ReservationVO;

/**
 * 预约服务，负责预约创建、查询、取消、签到、主动完成及状态收敛。
 *
 * <p>创建链路使用 Redis Lua 脚本提供幂等加速、满员拦截和短期抢占控制；Redis 异常时降级放行，
 * 最终一致性由数据库行锁、条件更新和唯一索引保证。</p>
 */
public interface ReservationService {

    /**
     * 查询预约详情。
     *
     * @param reservationId 预约 ID
     * @param userId 当前操作用户 ID
     * @param admin 是否以管理员身份查询；管理员可查看任意用户的预约
     * @return 包含资源、时段和签到信息的预约详情
     */
    ReservationVO getReservationById(Long reservationId, Long userId, boolean admin);

    /**
     * 创建预约。
     *
     * <p>同一用户和 {@code requestId} 的重复请求返回已有预约；请求指纹不一致时拒绝复用。
     * 数据库事务内依次完成时段与用户行锁、幂等复查、时间重叠校验、名额扣减和预约落库。</p>
     *
     * @param userId 预约用户 ID
     * @param dto 预约请求，包含研修室、时段、幂等请求 ID 和备注
     * @return 创建成功的预约，或幂等命中时已存在的预约
     */
    ReservationVO createReservation(Long userId, ReservationDTO dto);

    /**
     * 分页查询当前用户的预约，并填充签到截止时间和当前是否可签到。
     *
     * @param userId 当前用户 ID
     * @param queryDTO 分页、状态、资源名称及日期范围筛选条件；传 {@code null} 时使用默认条件
     * @return 当前用户的预约分页结果
     */
    PageResult<ReservationVO> getMyReservations(Long userId, ReservationPageQueryDTO queryDTO);

    /**
     * 管理员分页查询全部预约，并填充签到相关展示字段。
     *
     * @param queryDTO 分页、状态、资源名称、学号及日期范围筛选条件；传 {@code null} 时使用默认条件
     * @return 全量预约的分页结果
     */
    PageResult<ReservationVO> getReservationsForAdmin(ReservationAdminQueryDTO queryDTO);

    /**
     * 取消预约。
     *
     * <p>仅未签到且尚未开始的 {@code CONFIRMED} 预约可以取消。取消成功后回补时段名额，
     * 并尝试递补候补队首用户。</p>
     *
     * @param reservationId 预约 ID
     * @param userId 当前操作用户 ID
     * @param admin 是否以管理员身份操作；管理员可取消任意用户的预约
     * @return 取消后的预约详情
     */
    ReservationVO cancelReservation(Long reservationId, Long userId, boolean admin);

    /**
     * 按预约状态机将预约流转到指定状态。
     *
     * <p>流转到 {@code CANCELLED} 复用取消校验，流转到 {@code COMPLETED} 复用完成校验；
     * {@code EXPIRED} 仅允许系统定时任务设置。</p>
     *
     * @param reservationId 预约 ID
     * @param targetStatus 目标预约状态
     * @param userId 当前操作用户 ID
     * @param admin 是否以管理员身份操作
     * @return 流转后的预约详情
     */
    ReservationVO changeStatus(Long reservationId, ReservationStatus targetStatus, Long userId, boolean admin);

    /**
     * 分批将时段已结束且已签到的 {@code CONFIRMED} 预约置为 {@code COMPLETED}。
     *
     * <p>每条预约使用独立短事务，单条失败不影响其他记录；完成后不回补名额。</p>
     *
     * @return 本轮实际完成状态流转的预约数量
     */
    int completeFinishedReservations();

    /**
     * 为预约确认签到。
     *
     * <p>仅本人或管理员可为 {@code CONFIRMED} 且未签到的预约签到；当前时间必须位于
     * 时段开始之后、签到宽限期结束之前。条件更新保证同一预约只签到一次。</p>
     *
     * @param reservationId 预约 ID
     * @param userId 当前操作用户 ID
     * @param admin 是否以管理员身份代签到
     * @return 签到成功时返回 {@code true}
     */
    boolean checkInReservation(Long reservationId, Long userId, boolean admin);

    /**
     * 分批将超过签到宽限期仍未签到的 {@code CONFIRMED} 预约置为 {@code EXPIRED}。
     *
     * <p>每条预约使用独立短事务；过期成功后回补占用计数，但不再向候补用户分配该已开始的时段。</p>
     *
     * @return 本轮实际过期的预约数量
     */
    int expireUnCheckedInReservations();

    /**
     * 主动完成预约。
     *
     * <p>普通用户必须已签到，管理员可跳过签到要求；当前时间必须处于时段开始与结束之间。
     * 完成后名额不再回补。</p>
     *
     * @param reservationId 预约 ID
     * @param userId 当前操作用户 ID
     * @param admin 是否以管理员身份操作
     */
    ReservationVO completeReservation(Long reservationId, Long userId, boolean admin);
}
