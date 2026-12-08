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

@Mapper
public interface WaitlistMapper extends BaseMapper<Waitlist> {
    /**
     * 查询指定时间段的最大队列号
     * @param slotId
     * @return
     */
    @Select("SELECT COALESCE(MAX(queue_no), 0) + 1 FROM waitlist WHERE slot_id =#{slotId} FOR UPDATE")
    int selectMaxQueueNo(Long slotId);

    /**
     * 查询指定时间段的第一个等待中的候补条目
     * @param slotId
     * @return
     */
    Waitlist selectFirstWaitingBySlotId(Long slotId);

    /**
     * 标记等待列表条目为已过期
     * @param waitlistId
     * @param status
     * @param now
     * @return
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
     * 批量过期：按关联时段的开始时间到期后置为 EXPIRED，同时清空 active_key，
     * 释放唯一键，避免过期记录永久占用用户的候补资格。
     *
     * @param today   当前日期
     * @param nowTime 当前时间
     * @param now     当前时间（写入 updated_at）
     * @return 影响行数
     */
    int expireWaitingBefore(@Param("today") LocalDate today,
                            @Param("nowTime") LocalTime nowTime,
                            @Param("now") LocalDateTime now);

    /**
     * 分页查询候补列表。
     *
     * <p>{@code userId} 与 {@code studentNumber} 都为空时表示管理端查询全部；
     * 用户端固定传入当前用户 ID。</p>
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
