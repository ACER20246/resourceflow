package com.github.acer20246.resourceflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.acer20246.resourceflow.common.enums.WaitlistStatus;
import com.github.acer20246.resourceflow.entity.Waitlist;
import com.github.acer20246.resourceflow.vo.WaitListDetailVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

/** 候补队列数据访问接口（{@code waitlist} 表，{@code uk_waitlists_active_key} 保证同用户同时段至多一条活跃候补）。 */
@Mapper
public interface WaitlistMapper extends BaseMapper<Waitlist> {
    /**
     * 查询指定时段的下一个候补序号（FOR UPDATE），并发写入由唯一索引兜底。
     *
     * @param slotId 时段 ID
     * @return 当前最大候补序号加一；该时段尚无候补时返回 {@code 1}
     */
    @Select("SELECT COALESCE(MAX(queue_no), 0) + 1 FROM waitlist WHERE slot_id =#{slotId} FOR UPDATE")
    int selectMaxQueueNo(Long slotId);

    /**
     * 查询并排他锁定指定时段队首的 WAITING 候补，按候补序号及创建时间升序确定队首。
     *
     * @param slotId 时段 ID
     * @return 队首候补；无等待中的候补时返回 {@code null}
     */
    Waitlist selectFirstWaitingBySlotId(Long slotId);

    /**
     * 将指定 WAITING 候补条件更新为目标状态并清空 {@code active_key}。
     *
     * @param waitlistId 候补记录 ID
     * @param status 要写入的候补状态
     * @param now 记录更新时间
     * @return 受影响行数；{@code 0} 表示记录不存在或已不处于 WAITING 状态
     */
    @Update("""
        UPDATE waitlist SET status = #{status},updated_at = #{now}, active_key = null
        WHERE waitlist_id = #{waitlistId} AND status = 'WAITING'
        """)
    int markSkipped(@Param("waitlistId") Long waitlistId,
                    @Param("status") String status,
                    @Param("now") LocalDateTime now);

    /**
     * 将指定 WAITING 候补条件更新为 CANCELLED，记录取消时间并清空 {@code active_key}。
     *
     * <p>不能使用默认忽略 {@code null} 字段的 updateById，否则无法释放活跃候补唯一键。</p>
     *
     * @param waitlistId 候补记录 ID
     * @param userId 用户 ID；为 {@code null} 时不按用户过滤
     * @param now 取消时间及记录更新时间
     * @return 受影响行数；{@code 0} 表示记录不存在、用户不匹配或已不处于 WAITING 状态
     */
    int cancelWaiting(@Param("waitlistId") Long waitlistId,
                      @Param("userId") Long userId,
                      @Param("now") LocalDateTime now);

    /**
     * 将指定 WAITING 候补条件更新为 PROMOTED，记录递补时间并清空 {@code active_key}。
     *
     * @param waitlistId 候补记录 ID
     * @param now 递补时间及记录更新时间
     * @return 受影响行数；{@code 0} 表示记录不存在或已不处于 WAITING 状态
     */
    int markPromoted(@Param("waitlistId") Long waitlistId,
                     @Param("now") LocalDateTime now);

    /**
     * 分批查询关联时段已开始的 WAITING 候补 ID。
     *
     * @param today 当前日期
     * @param nowTime 当前时间；当日开始时间早于或等于该值的时段会被纳入查询
     * @param limit 本批最多返回的记录数
     * @return 按候补 ID 升序排列的过期候补 ID；无匹配记录时返回空列表
     */
    List<Long> selectExpiredWaitingIds(@Param("today") LocalDate today,
                                       @Param("nowTime") LocalTime nowTime,
                                       @Param("limit") int limit);

    /**
     * 按 ID 批量将仍处于 WAITING 状态的候补置为 EXPIRED，并清空 {@code active_key}。
     *
     * @param ids 待过期的候补记录 ID 列表
     * @param now 记录更新时间
     * @return 实际更新的候补记录数
     */
    int expireByIds(@Param("ids") List<Long> ids,
                    @Param("now") LocalDateTime now);

    /**
     * 分页查询候补列表，关联时段、研修室和用户信息，按创建时间及候补 ID 倒序排列。
     *
     * @param page 分页参数及结果承载对象
     * @param userId 用户 ID；为 {@code null} 时不按用户过滤
     * @param status 候补状态；为 {@code null} 时不按状态过滤
     * @param resourceName 研修室名称模糊查询关键字；为 {@code null} 或空串时不按名称过滤
     * @param studentNumber 学号；为 {@code null} 或空串时不按学号过滤
     * @param from 创建时间下界（含）；为 {@code null} 时不限制下界
     * @param to 创建时间上界（不含）；为 {@code null} 时不限制上界
     * @return 候补详情分页结果
     */
    IPage<WaitListDetailVO> getWaitList(
            Page<WaitListDetailVO> page,
            @Param("userId") Long userId,
            @Param("status") WaitlistStatus status,
            @Param("resourceName") String resourceName,
            @Param("studentNumber") String studentNumber,
            @Param("from") LocalDateTime from,
            @Param("to") LocalDateTime to);

    /**
     * 查询候补详情，并关联时段、研修室和用户信息。
     *
     * @param waitlistId 候补记录 ID
     * @return 候补详情；不存在时返回 {@code null}
     */
    WaitListDetailVO getWaitlistDetails(Long waitlistId);
}
