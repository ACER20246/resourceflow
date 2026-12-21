package com.github.acer20246.resourceflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.github.acer20246.resourceflow.common.enums.OutboxEventStatus;
import com.github.acer20246.resourceflow.entity.OutboxEvent;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface OutboxEventMapper extends BaseMapper<OutboxEvent> {
    /**
     * 查找所有待发送的事件，按 event_id 升序排列，支持分页。
     */
    @Select("""
            SELECT * FROM outbox_event
            WHERE  status = 'PENDING' AND next_retry_at <= NOW(3)
            ORDER BY event_id ASC
            LIMIT #{limit}
            """)
    List<OutboxEvent> selectPending(@Param("limit")Integer limit);

    /**
     * 将指定事件标记为已发送。
     */
    @Update("""
            UPDATE outbox_event
            SET status = 'SENT', updated_at = NOW(3)
            WHERE event_id = #{eventId} AND status = 'PENDING'
            """)
    int markSent(@Param("eventId")Long eventId);

    /**
     * 将指定事件标记为发送失败，并更新重试次数和下次重试时间。
     */
    @Update("""
            UPDATE outbox_event
            SET status = 'PENDING', retry_count = #{retryCount}, next_retry_at = #{nextRetryAt}, updated_at = NOW(3)
            WHERE event_id = #{eventId} AND status = 'PENDING'
            """)
    int markRetry(@Param("eventId")Long eventId, @Param("retryCount") int retryCount, @Param("nextRetryAt") LocalDateTime nextRetryAt);

    /**
     * 将指定事件标记为发送失败且不再重试（死信）。
     */
    @Update("""
            UPDATE outbox_event
            SET status = 'DEAD', updated_at = NOW(3)
            WHERE event_id = #{eventId} AND status = 'PENDING'
            """)
    int markDead(@Param("eventId")Long eventId);
}
