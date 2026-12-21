package com.github.acer20246.resourceflow.service;

import com.github.acer20246.resourceflow.common.result.PageResult;
import com.github.acer20246.resourceflow.dto.WaitlistAdminQueryDTO;
import com.github.acer20246.resourceflow.dto.WaitlistDTO;
import com.github.acer20246.resourceflow.dto.WaitlistPageQueryDTO;
import com.github.acer20246.resourceflow.vo.WaitListDetailVO;
import com.github.acer20246.resourceflow.vo.WaitlistVO;

/**
 * 候补服务，负责候补入队、查询、取消、自动递补与过期清理。
 *
 * <p>同一用户在同一时段最多保留一条活跃候补；候补取消、递补和过期均通过条件更新清空活跃键，
 * 唯一索引负责并发情况下的最终去重。</p>
 */
public interface WaitlistService {

    /**
     * 加入指定已满时段的候补队列。
     *
     * <p>同一 {@code requestId} 重试返回已有结果，但请求中的时段发生变化时拒绝复用。
     * 入队前校验时段状态、用户预约冲突、活跃候补数量等条件，并按 FIFO 分配队列序号。</p>
     *
     * @param item 候补请求，包含时段 ID 和幂等请求 ID
     * @param userId 当前用户 ID
     * @return 新建或幂等命中的候补视图，包含候补 ID、时段、状态和队列序号
     */
    WaitlistVO joinWaitlist(WaitlistDTO item, Long userId);

    /**
     * 分页查询当前用户的候补记录。
     *
     * @param query 分页、状态、资源名称及日期范围筛选条件；传 {@code null} 时使用默认条件
     * @param userId 当前用户 ID
     * @return 当前用户的候补详情分页结果
     */
    PageResult<WaitListDetailVO> getMyWaitlists(WaitlistPageQueryDTO query, Long userId);

    /**
     * 管理员分页查询全部候补记录。
     *
     * @param query 分页、状态、资源名称、学号及日期范围筛选条件；传 {@code null} 时使用默认条件
     * @return 全量候补详情分页结果
     */
    PageResult<WaitListDetailVO> getWaitlistsForAdmin(WaitlistAdminQueryDTO query);

    /**
     * 查询指定候补的详情。
     *
     * @param waitlistId 候补记录 ID
     * @param userId 当前用户 ID
     * @return 关联时段、研修室等信息的候补详情
     */
    WaitListDetailVO getWaitlistDetails(Long waitlistId, Long userId);

    /**
     * 用户取消自己的 {@code WAITING} 候补。
     *
     * @param waitlistId 候补记录 ID
     * @param userId 当前用户 ID
     */
    void cancelWaitlist(Long waitlistId, Long userId);

    /**
     * 管理员取消任意用户的 {@code WAITING} 候补。
     *
     * @param waitlistId 候补记录 ID
     */
    void cancelWaitlistForAdmin(Long waitlistId);

    /**
     * 名额释放后，按队列顺序递补首位仍有效的候补用户。
     *
     * <p>依赖调用方持有时段行锁。被禁用、不存在、已有同时段预约或存在时间重叠的用户会被跳过；
     * 因时段或资源暂不可用导致无法递补时保留队列，系统异常则抛出以便事务回滚和重试。</p>
     *
     * @param slotId 已释放名额的时段 ID
     * @return 成功为一名候补用户创建预约返回 {@code true}；没有可递补用户、
     *         时段已不适于递补或资源不可用时返回 {@code false}
     * @throws IllegalArgumentException 当时段 ID 为空时抛出
     */
    Boolean promoteNext(Long slotId);

    /**
     * 分批清理关联时段已开始的 {@code WAITING} 候补，将其置为 {@code EXPIRED} 并清空活跃键。
     *
     * @return 本轮实际过期的候补数量
     */
    int expireWaitlists();
}
