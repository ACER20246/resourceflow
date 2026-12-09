package com.github.acer20246.resourceflow.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.github.acer20246.resourceflow.common.enums.WaitlistStatus;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 候补记录实体，对应 {@code waitlist} 表。
 *
 * <p>研修室时间段满员时，用户按先来先服务原则加入候补队列；同一时间段内
 * {@code queue_no} 唯一，同一用户对同一时间段最多保留一条活跃候补。</p>
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Waitlist {
    /** 候补记录 ID，数据库自增主键 */
    @TableId(value = "waitlist_id", type = IdType.AUTO)
    private Long waitlistId;
    /** 候补用户 ID */
    private Long userId;
    /** 候补的时间段 ID */
    private Long slotId;
    /** 客户端幂等请求号，与用户 ID 组成唯一键，防止重复提交 */
    private String requestId;
    /** 活跃候补唯一键，仅活跃状态有值，由唯一索引保证同一时段不重复候补 */
    private String activeKey;
    /** 研修室 ID，冗余自时间段，便于按研修室查询 */
    private Long resourceId;
    /** 该时间段内的候补序号，从 1 开始，同时段内唯一 */
    private Integer queueNo;
    /** 候补状态：WAITING/PROMOTED/CANCELLED/EXPIRED */
    private WaitlistStatus status;
    /** 加入候补时间 */
    private LocalDateTime createdAt;
    /** 递补成功时间，未递补时为 null */
    private LocalDateTime promotedAt;
    /** 最后更新时间 */
    private LocalDateTime updatedAt;
    /** 取消候补时间，未取消时为 null */
    private LocalDateTime cancelledAt;
}
