package com.github.acer20246.resourceflow.service;

import com.github.acer20246.resourceflow.common.result.PageResult;
import com.github.acer20246.resourceflow.dto.WaitlistAdminQueryDTO;
import com.github.acer20246.resourceflow.dto.WaitlistDTO;
import com.github.acer20246.resourceflow.dto.WaitlistPageQueryDTO;
import com.github.acer20246.resourceflow.vo.WaitListDetailVO;
import com.github.acer20246.resourceflow.vo.WaitlistVO;

/**
 * 候补服务：负责用户加入候补、候补查询与取消，以及名额释放后的候补递补和过期清理。
 *
 * <p>候补只允许针对已启用、尚未开始且已约满的时段；同一用户同一时段最多一条有效候补。
 * 状态流转均使用条件更新并清空活跃键，防止并发重复流转。</p>
 */
public interface WaitlistService {
    /**
     * 加入候补。同一 requestId 重试会返回已有结果。
     *
     * <p>时段需已约满且尚未开始；用户不能已在该时段候补或已有有效预约。</p>
     *
     * @param item   候补请求
     * @param userId 当前用户 ID
     * @return 加入后的候补记录
     */
    WaitlistVO joinWaitlist(WaitlistDTO item, Long userId);

    /**
     * 分页查询当前用户的候补记录。
     *
     * @param query  分页与筛选条件，可为空
     * @param userId 当前用户 ID
     * @return 候补分页结果
     */
    PageResult<WaitListDetailVO> getMyWaitlists(WaitlistPageQueryDTO query, Long userId);

    /**
     * 管理员分页查询全部候补，可按状态、学号和创建时间区间过滤。
     *
     * @param query 分页与筛选条件，可为空
     * @return 候补分页结果
     */
    PageResult<WaitListDetailVO> getWaitlistsForAdmin(WaitlistAdminQueryDTO query);

    /**
     * 查询候补详情，普通用户只能查看自己的候补。
     *
     * @param waitlistId 候补 ID
     * @param userId     当前用户 ID
     * @return 候补详情
     */
    WaitListDetailVO getWaitlistDetails(Long waitlistId, Long userId);

    /**
     * 用户取消自己的候补，仅 WAITING 状态可取消。
     *
     * @param waitlistId 候补 ID
     * @param userId     当前用户 ID
     */
    void cancelWaitlist(Long waitlistId, Long userId);

    /** 管理员取消任意用户的 WAITING 候补，仍使用条件更新防止并发重复流转。 */
    void cancelWaitlistForAdmin(Long waitlistId);

    /**
     * 名额释放后尝试递补该时段队首候补。
     *
     * <p>依赖调用方已持有对应时段行锁；会跳过已停用、已有冲突预约等无效候补。</p>
     *
     * @param slotId 时间段 ID
     * @return true 表示成功递补一人，false 表示没有可递补的候补或时段已不可用
     */
    Boolean promoteNext(Long slotId);

    /**
     * 清理已开始或已过期的候补记录，并清空活跃键以允许用户重新排队。
     *
     * @return 过期的候补数量
     */
    int expireWaitlists();
}