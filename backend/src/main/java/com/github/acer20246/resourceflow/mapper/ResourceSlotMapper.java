package com.github.acer20246.resourceflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.github.acer20246.resourceflow.entity.ResourceSlot;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/**
 * 预约时间段数据访问接口，对应 {@code resource_slot} 表。
 *
 * <p>每个时段记录某研修室在指定日期的一段可预约时间，通过 {@code reserved_count}
 * 与 {@code booking_capacity} 控制库存，是防止超卖的核心表。</p>
 */
@Mapper
public interface ResourceSlotMapper extends BaseMapper<ResourceSlot> {

    /**
     * 原子占用一个名额。
     *
     * <p>仅当状态为 AVAILABLE/FULL 且剩余名额大于 0 时更新成功；只有影响行数为 1
     * 才允许写入预约记录。这里把 status 的计算放在 reserved_count 之前，因为 MySQL
     * 单表 UPDATE 按 SET 子句从左到右赋值，后面的表达式会读到已更新的值。</p>
     *
     * @param slotId 时间段 ID
     * @return 影响行数，0 表示名额已被抢完或时间段不可预约
     */
    int tryOccupy(@Param("slotId") Long slotId);

    /**
     * 回补一个名额，用于预约取消。
     *
     * <p>已预约数减一（下限为 0），若原状态为 FULL 则恢复为 AVAILABLE；
     * 时段本身已不可预约时不会重新开放。</p>
     *
     * @param slotId 时间段 ID
     * @return 影响行数，0 表示时段不存在或已无名额可回补
     */
    int release(@Param("slotId") Long slotId);

    /**
     * 回补一个未签到预约的占用计数，并将已开始的时段置为 EXPIRED。
     * 该路径不重新开放时段，也不触发候补递补。
     *
     * @param slotId 时间段 ID
     * @return 影响行数
     */
    int releaseExpired(@Param("slotId") Long slotId);

    /**
     * 按 ID 查询并锁定时段行。
     *
     * <p>SQL 带 {@code FOR UPDATE}，需在事务中调用，用于需要先读后改的并发控制场景。</p>
     *
     * @param slotId 时间段 ID
     * @return 时段记录；不存在时返回 null
     */
    ResourceSlot selectByIdForUpdate(@Param("slotId") Long slotId);

    /**
     * 基于版本号更新时段状态，用于启用/停用的并发控制。
     *
     * <p>只有库中 version 与传入值一致时才会更新，并将 version 加一；
     * 返回 0 表示期间已被其他请求修改，调用方应提示刷新后重试。</p>
     *
     * @param slotId  时间段 ID
     * @param status  目标状态
     * @param version 读取时的版本号
     * @return 影响行数
     */
    int updateStatusWithVersion(@Param("slotId") Long slotId,
                                @Param("status") String status,
                                @Param("version") Integer version);

    /**
     * 分批将已结束的 AVAILABLE/FULL 时段状态收敛为 EXPIRED。
     *
     * <p>判定条件为时段日期早于当前日期，或为当天且结束时间已到；不修改 reserved_count，
     * 也不覆盖管理员手动设置的 DISABLED 状态。</p>
     *
     * @param today   当前日期
     * @param nowTime 当前时刻
     * @param limit   单批上限，避免长事务与大范围锁表
     * @return 影响行数
     */
    int expireResourceSlots(@Param("today") LocalDate today,
                            @Param("nowTime") LocalTime nowTime,
                            @Param("limit") int limit);

    /**
     * 批量插入时段。
     *
     * <p>使用 {@code INSERT IGNORE}：与唯一索引 {@code uk_resource_slot_time} 冲突的时段会被跳过，
     * 因此可重复执行而不产生重复数据。</p>
     *
     * @param slots 待插入的时段列表，不能为空
     * @return 实际插入的行数
     */
    int batchInsert(@Param("slots") List<ResourceSlot> slots);
}