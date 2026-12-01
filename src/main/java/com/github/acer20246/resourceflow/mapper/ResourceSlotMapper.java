package com.github.acer20246.resourceflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.github.acer20246.resourceflow.entity.ResourceSlot;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

@Mapper
public interface ResourceSlotMapper extends BaseMapper<ResourceSlot> {

    /**
     * 原子占用一个名额。
     *
     * <p>只有影响行数为 1 时才允许写入预约记录。这里把 status 的计算放在 reserved_count
     * 之前，因为 MySQL 单表 UPDATE 按 SET 子句从左到右赋值，后面的表达式会读到已更新的值。</p>
     *
     * @param slotId 时间段 ID
     * @return 影响行数，0 表示名额已被抢完或时间段不可预约
     */
    int tryOccupy(@Param("slotId") Long slotId);

    /**
     * 回补一个名额，用于取消和失效。
     * @param slotId 时间段 ID
     * @return 影响行数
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
     * 时段行锁查询
     * @param slotId 时间段 ID
     * @return 查询到的资源时段信息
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
     * @param today   当前日期
     * @param nowTime 当前时间
     * @param limit   单批上限，避免长事务与大范围锁表
     * @return 影响行数
     */
    int expireResourceSlots(@Param("today") LocalDate today,
                            @Param("nowTime") LocalTime nowTime,
                            @Param("limit") int limit);

    int batchInsert(@Param("slots") List<ResourceSlot> slots);
}