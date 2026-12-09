package com.github.acer20246.resourceflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.acer20246.resourceflow.common.enums.ReservationStatus;
import com.github.acer20246.resourceflow.entity.Reservation;
import com.github.acer20246.resourceflow.vo.ReservationVO;
import com.github.acer20246.resourceflow.vo.SlotConflictVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Collection;
import java.util.List;

/**
 * 预约记录数据访问接口，对应 {@code reservation} 表。
 *
 * <p>预约状态通过条件更新流转；{@code active_key} 唯一索引保证同一时段最多一笔有效预约。</p>
 */
@Mapper
public interface ReservationMapper extends BaseMapper<Reservation> {

    /**
     * 查询同一用户在指定日期内与给定时间区间重叠的活跃预约。
     * <p>重叠判定使用半开区间 {@code [start, end)}：
     * {@code existing.start < new.end AND existing.end > new.start}，
     * 因此 09:00-10:00 与 10:00-11:00 不会被判定为冲突。</p>
     *
     * @param userId               用户 ID
     * @param slotDate             预约日期
     * @param startTime            新预约开始时间
     * @param endTime              新预约结束时间
     * @param excludeReservationId 需要排除的预约 ID，可为空
     * @param occupyingStatuses    参与冲突判断的状态集合，见 ReservationStatus.occupyingNames()
     * @return 冲突预约，无冲突返回 null
     */
    SlotConflictVO selectUserOverlaps(@Param("userId") Long userId,
                                      @Param("slotDate") LocalDate slotDate,
                                      @Param("startTime") LocalTime startTime,
                                      @Param("endTime") LocalTime endTime,
                                      @Param("excludeReservationId") Long excludeReservationId,
                                      @Param("occupyingStatuses") Collection<String> occupyingStatuses);

    /**
     * 按状态机流转预约状态，使用 compare-and-set 保证并发安全与幂等。
     *
     * <p>仅当库中状态等于 {@code expected} 时才更新，因此重复提交或重复消费只有一次生效；
     * 流转到非占用态（如 CANCELLED/COMPLETED/EXPIRED）时会清空 active_key，
     * 取消操作还要求尚未签到。</p>
     *
     * @param reservationId 预约 ID
     * @param expected      期望的当前状态，不匹配则不更新
     * @param target        目标状态
     * @param now           当前时间
     * @return 影响行数，0 表示状态已被并发修改
     */
    int transit(@Param("reservationId") Long reservationId,
                @Param("expected") String expected,
                @Param("target") String target,
                @Param("now") LocalDateTime now);

    /**
     * 查询时段已结束且已签到的确认预约，供定时任务批量置为已完成。
     *
     * <p>仅返回 status 为 CONFIRMED、checked_in_at 非空、且时段结束时间不晚于给定时间的记录，
     * 按预约 ID 升序取指定数量。</p>
     *
     * @param targetDate 当前日期
     * @param targetTime 当前时刻
     * @param limit      单批上限，避免长事务
     * @return 待完成的预约列表
     */
    List<Reservation> selectFinishedConfirmed(@Param("targetDate") LocalDate targetDate, @Param("targetTime") LocalTime targetTime,@Param("limit") int limit);

    /**
     * 签到：只有 CONFIRMED 状态的预约才能签到，且只能签到一次。
     *
     * <p>条件更新把 checked_in_at 从 NULL 写为当前时间，重复调用影响行数为 0。</p>
     *
     * @param reservationId 预约 ID
     * @return 影响行数，0 表示预约不存在、状态不符或已签到
     */
    @Update("UPDATE reservation SET checked_in_at = NOW(3) WHERE reservation_id = #{reservationId} AND status = 'CONFIRMED' AND checked_in_at IS NULL")
    int checkInReservation(Long reservationId);

    /**
     * 查询已到开始时间但仍未签到的确认预约，供定时任务批量置为过期。
     *
     * <p>仅返回 status 为 CONFIRMED、checked_in_at 为空，且时段开始时间不晚于给定时间的记录，
     * 按预约 ID 升序取指定数量。</p>
     *
     * @param targetDate 当前日期
     * @param targetTime 当前时刻
     * @param limit      单批上限，避免长事务
     * @return 待过期的未签到预约列表
     */
    List<Reservation> selectExpiredCheckIn(@Param("targetDate") LocalDate targetDate, @Param("targetTime") LocalTime targetTime, @Param("limit") int limit);

    /**
     * 将指定未签到预约标记为过期。
     *
     * <p>更新条件同时校验预约 ID、CONFIRMED 状态、未签到以及时段开始时间已到，
     * 重复执行或状态已变化时影响行数为 0。</p>
     *
     * @param targetDate    当前日期，用于再次校验时段已开始
     * @param targetTime    当前时刻，用于再次校验时段已开始
     * @param reservationId 预约 ID
     * @param now           当前时间，写入 expired_at 与 updated_at
     * @return 影响行数，0 表示不满足过期条件
     */
    int expireUncheckedIn(@Param("targetDate") LocalDate targetDate,
                          @Param("targetTime") LocalTime targetTime,
                          @Param("reservationId") Long reservationId,
                          @Param("now") LocalDateTime now);


    /**
     * 分页查询预约列表，关联时间段、研修室和用户信息。
     *
     * <p>各筛选条件为空时忽略该条件；{@code userId} 与 {@code studentNumber} 都为空时
     * 表示管理端查询全部，用户端固定传入当前用户 ID。结果按创建时间倒序排列。</p>
     *
     * @param page          分页参数
     * @param userId        用户 ID，为空时不限制
     * @param status        预约状态，为空时不限制
     * @param resourceName  研修室名称，模糊匹配
     * @param studentNumber 学号或工号，精确匹配
     * @param from          创建时间下界（含）
     * @param to            创建时间上界（不含）
     * @return 预约分页结果
     */
    IPage<ReservationVO> getReservation(
            Page<ReservationVO> page,
            @Param("userId") Long userId,
            @Param("status") ReservationStatus status,
            @Param("resourceName") String resourceName,
            @Param("studentNumber") String studentNumber,
            @Param("from") LocalDateTime from,
            @Param("to") LocalDateTime to);
}
