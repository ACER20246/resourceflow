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

/**
 * 候补队列数据访问接口，对应 {@code waitlist} 表。
 *
 * <p>候补仅在时间段满员时产生，按加入顺序排队；同一用户对同一时间段最多只能有一条
 * 活跃候补，由唯一索引 {@code uk_waitlists_active_key} 在物理层保证。</p>
 */
@Mapper
public interface WaitlistMapper extends BaseMapper<Waitlist> {
    /**
     * 查询指定时间段的下一个候补序号。
     *
     * <p>SQL 追加 {@code FOR UPDATE}，需在事务中调用；同一时段序号不重复最终由唯一索引
     * {@code uk_waitlists_slot_queue} 兜底。该时间段暂无候补时返回 1。</p>
     *
     * @param slotId 时间段 ID
     * @return 下一个可用候补序号（从 1 开始）
     */
    @Select("SELECT COALESCE(MAX(queue_no), 0) + 1 FROM waitlist WHERE slot_id =#{slotId} FOR UPDATE")
    int selectMaxQueueNo(Long slotId);

    /**
     * 查询指定时间段排队最靠前的等待中候补，并锁定该行。
     *
     * <p>按候补序号、加入时间升序取第一条，用于名额释放后的递补。</p>
     *
     * @param slotId 时间段 ID
     * @return 队首候补；没有等待中的候补时返回 null
     */
    Waitlist selectFirstWaitingBySlotId(Long slotId);

    /**
     * 将等待中的候补置为指定终态（如 EXPIRED），同时清空活跃键以释放唯一索引。
     *
     * <p>更新条件包含 {@code status = 'WAITING'}，重复调用或状态已被并发修改时影响行数为 0，
     * 可用于幂等处理。</p>
     *
     * @param waitlistId 候补记录 ID
     * @param status     目标状态
     * @param now        当前时间，写入 updated_at
     * @return 影响行数，0 表示记录不存在或已不是 WAITING
     */
    @Update("""
        UPDATE waitlist SET status = #{status},updated_at = #{now}, active_key = null
        WHERE waitlist_id = #{waitlistId} AND status = 'WAITING'
        """)
    int markSkipped(@Param("waitlistId") Long waitlistId,
                    @Param("status") String status,
                    @Param("now") LocalDateTime now);

    /**
     * 取消候补：仅允许 WAITING 状态，同时原子清空 active_key。
     *
     * <p>不能用 {@code updateById} 代替：MyBatis-Plus 默认忽略 null 字段，
     * 把 activeKey 置为 null 后不会写库，唯一键 {@code uk_waitlists_active_key}
     * 会一直占用，用户取消后无法再次加入同一时段。</p>
     *
     * @param waitlistId 候补记录 ID
     * @param userId     用户 ID，用于校验归属
     * @param now        当前时间
     * @return 影响行数，0 表示记录不存在、不属于该用户或状态已不是 WAITING
     */
    int cancelWaiting(@Param("waitlistId") Long waitlistId,
                      @Param("userId") Long userId,
                      @Param("now") LocalDateTime now);

    /**
     * 递补成功：仅允许 WAITING 状态，同时原子清空 active_key 并记录递补时间。
     *
     * @param waitlistId 候补记录 ID
     * @param now        当前时间
     * @return 影响行数，0 表示状态已被并发修改
     */
    int markPromoted(@Param("waitlistId") Long waitlistId,
                     @Param("now") LocalDateTime now);

    /**
     * 批量过期：将关联时段的开始时间已到（含）的等待中候补置为 EXPIRED，
     * 同时清空 active_key 释放唯一键，避免过期记录永久占用用户的候补资格。
     *
     * <p>以时段开始时间为截止点，而不是时段结束时间；单条 UPDATE 完成全量处理。</p>
     *
     * @param today   当前日期
     * @param nowTime 当前时刻，用于判断当天时段是否已开始
     * @param now     当前时间，写入 updated_at
     * @return 影响行数
     */
    int expireWaitingBefore(@Param("today") LocalDate today,
                            @Param("nowTime") LocalTime nowTime,
                            @Param("now") LocalDateTime now);

    /**
     * 分页查询候补列表，关联时间段、研修室和用户信息。
     *
     * <p>各筛选条件为空时忽略该条件；{@code userId} 与 {@code studentNumber} 都为空时
     * 表示管理端查询全部，用户端固定传入当前用户 ID。结果按创建时间倒序排列。</p>
     *
     * @param page          分页参数
     * @param userId        用户 ID，为空时不限制
     * @param status        候补状态，为空时不限制
     * @param resourceName  研修室名称，模糊匹配
     * @param studentNumber 学号或工号，精确匹配
     * @param from          创建时间下界（含）
     * @param to            创建时间上界（不含）
     * @return 候补分页结果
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
     * 查询候补详情。
     *
     * @param waitlistId 候补记录 ID
     * @return 候补详情，若不存在则返回 null
     */
    WaitListDetailVO getWaitlistDetails(Long waitlistId);
}
