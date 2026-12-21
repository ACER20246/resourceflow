package com.github.acer20246.resourceflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.github.acer20246.resourceflow.entity.ResourceSlot;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/** 预约时间段数据访问接口（{@code resource_slot} 表）。 */
@Mapper
public interface ResourceSlotMapper extends BaseMapper<ResourceSlot> {

    /**
     * 原子占用一个名额，并在达到容量时将状态置为 FULL。
     *
     * <p>SQL 的 SET 顺序先计算状态再递增已预约数；仅 AVAILABLE 或 FULL 且仍有剩余容量的时段可占用。</p>
     *
     * @param slotId 时段 ID
     * @return 受影响行数；{@code 1} 表示占用成功，{@code 0} 表示时段不可预约或名额已满
     */
    int tryOccupy(@Param("slotId") Long slotId);

    /**
     * 回补一个名额，并将 FULL 状态同步恢复为 AVAILABLE；已预约数不会减为负数。
     *
     * @param slotId 时段 ID
     * @return 受影响行数；{@code 0} 表示时段不存在或已预约数为 {@code 0}
     */
    int release(@Param("slotId") Long slotId);

    /**
     * 为未签到过期预约回补占用计数，并将时段置为 EXPIRED，不重新开放预约。
     *
     * @param slotId 时段 ID
     * @return 受影响行数；{@code 0} 表示时段不存在或已预约数为 {@code 0}
     */
    int releaseExpired(@Param("slotId") Long slotId);

    /**
     * 排他锁定时段行（FOR UPDATE）。
     *
     * @param slotId 时段 ID
     * @return 锁定的时段；不存在时返回 {@code null}
     */
    ResourceSlot selectByIdForUpdate(@Param("slotId") Long slotId);

    /**
     * 基于版本号乐观锁更新时段状态，成功后将版本号加一。
     *
     * @param slotId 时段 ID
     * @param status 目标状态
     * @param version 更新前读取到的版本号
     * @return 受影响行数；{@code 0} 表示时段不存在或版本号已变化
     */
    int updateStatusWithVersion(@Param("slotId") Long slotId,
                                @Param("status") String status,
                                @Param("version") Integer version);

    /**
     * 分批将已结束的 AVAILABLE 或 FULL 时段收敛为 EXPIRED，不覆盖 DISABLED 时段。
     *
     * @param today 当前日期
     * @param nowTime 当前时间；当日结束时间早于或等于该值的时段会被处理
     * @param limit 本批最多处理的记录数
     * @return 本次实际更新的时段数
     */
    int expireResourceSlots(@Param("today") LocalDate today,
                            @Param("nowTime") LocalTime nowTime,
                            @Param("limit") int limit);

    /**
     * 批量幂等插入 AVAILABLE 时段（INSERT IGNORE），忽略与已有唯一键冲突的记录。
     *
     * @param slots 待插入的时段列表
     * @return 实际插入的记录数，不包含因冲突被忽略的记录
     */
    int batchInsert(@Param("slots") List<ResourceSlot> slots);
}