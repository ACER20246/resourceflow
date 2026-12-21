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

/** 预约记录数据访问接口（{@code reservation} 表，{@code active_key} 唯一索引保证单时段至多一笔有效预约）。 */
@Mapper
public interface ReservationMapper extends BaseMapper<Reservation> {

    /**
     * 查询同一用户在指定日期内与给定半开区间 {@code [startTime, endTime)} 重叠的占用中预约。
     *
     * @param userId 用户 ID
     * @param slotDate 时段日期
     * @param startTime 待校验区间开始时间（含）
     * @param endTime 待校验区间结束时间（不含）
     * @param excludeReservationId 需要排除的预约 ID；为 {@code null} 时不排除任何预约
     * @param occupyingStatuses 参与重叠判断的占用状态名集合
     * @return 首条冲突预约信息；无冲突时返回 {@code null}
     */
    SlotConflictVO selectUserOverlaps(@Param("userId") Long userId,
                                      @Param("slotDate") LocalDate slotDate,
                                      @Param("startTime") LocalTime startTime,
                                      @Param("endTime") LocalTime endTime,
                                      @Param("excludeReservationId") Long excludeReservationId,
                                      @Param("occupyingStatuses") Collection<String> occupyingStatuses);

    /**
     * 以 CAS 条件更新预约状态，仅当前状态与期望状态一致时执行。
     *
     * <p>流转到非 CONFIRMED 状态时清空 {@code active_key}，并记录相应状态时间；取消操作额外要求预约尚未签到。</p>
     *
     * @param reservationId 预约 ID
     * @param expected 期望的当前状态
     * @param target 目标状态
     * @param now 状态更新时间
     * @return 受影响行数；{@code 0} 表示状态条件或取消前置条件不满足
     */
    int transit(@Param("reservationId") Long reservationId,
                @Param("expected") String expected,
                @Param("target") String target,
                @Param("now") LocalDateTime now);

    /**
     * 按 ID 游标分批查询时段已结束且已签到的 CONFIRMED 预约。
     *
     * @param targetDate 结束时间比较的日期基准
     * @param targetTime 结束时间比较的时间基准，结束时间点早于或等于该基准即满足条件
     * @param lastId 上一批最大预约 ID，仅查询 ID 大于该值的记录
     * @param limit 本批最多返回的记录数
     * @return 按预约 ID 升序排列的预约列表；无匹配记录时返回空列表
     */
    List<Reservation> selectFinishedConfirmed(@Param("targetDate") LocalDate targetDate,
                                              @Param("targetTime") LocalTime targetTime,
                                              @Param("lastId") long lastId,
                                              @Param("limit") int limit);

    /**
     * 条件更新签到时间，仅 CONFIRMED 且未签到的预约可签到一次。
     *
     * @param reservationId 预约 ID
     * @return 受影响行数；{@code 1} 表示签到成功，{@code 0} 表示预约不满足签到条件
     */
    @Update("UPDATE reservation SET checked_in_at = NOW(3) WHERE reservation_id = #{reservationId} AND status = 'CONFIRMED' AND checked_in_at IS NULL")
    int checkInReservation(Long reservationId);

    /**
     * 按 ID 游标分批查询已到开始时间但未签到的 CONFIRMED 预约。
     *
     * @param targetDate 开始时间比较的日期基准
     * @param targetTime 开始时间比较的时间基准，开始时间点早于或等于该基准即满足条件
     * @param lastId 上一批最大预约 ID，仅查询 ID 大于该值的记录
     * @param limit 本批最多返回的记录数
     * @return 按预约 ID 升序排列的预约列表；无匹配记录时返回空列表
     */
    List<Reservation> selectExpiredCheckIn(@Param("targetDate") LocalDate targetDate,
                                           @Param("targetTime") LocalTime targetTime,
                                           @Param("lastId") long lastId,
                                           @Param("limit") int limit);

    /**
     * 将已到开始时间且未签到的指定 CONFIRMED 预约置为 EXPIRED，并清空 {@code active_key}。
     *
     * @param targetDate 开始时间比较的日期基准
     * @param targetTime 开始时间比较的时间基准
     * @param reservationId 预约 ID
     * @param now 过期时间及记录更新时间
     * @return 受影响行数；{@code 0} 表示预约不存在或状态、签到及时间条件不满足
     */
    int expireUncheckedIn(@Param("targetDate") LocalDate targetDate,
                          @Param("targetTime") LocalTime targetTime,
                          @Param("reservationId") Long reservationId,
                          @Param("now") LocalDateTime now);


    /**
     * 分页查询预约列表，关联时段、研修室和用户信息，按创建时间及预约 ID 倒序排列。
     *
     * @param page 分页参数及结果承载对象
     * @param userId 用户 ID；为 {@code null} 时不按用户过滤
     * @param status 预约状态；为 {@code null} 时不按状态过滤
     * @param resourceName 研修室名称模糊查询关键字；为 {@code null} 或空串时不按名称过滤
     * @param studentNumber 学号；为 {@code null} 或空串时不按学号过滤
     * @param from 创建时间下界（含）；为 {@code null} 时不限制下界
     * @param to 创建时间上界（不含）；为 {@code null} 时不限制上界
     * @return 预约详情分页结果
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
