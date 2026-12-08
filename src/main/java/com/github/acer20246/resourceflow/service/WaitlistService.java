package com.github.acer20246.resourceflow.service;

import com.github.acer20246.resourceflow.common.result.PageResult;
import com.github.acer20246.resourceflow.dto.WaitlistAdminQueryDTO;
import com.github.acer20246.resourceflow.dto.WaitlistDTO;
import com.github.acer20246.resourceflow.dto.WaitlistPageQueryDTO;
import com.github.acer20246.resourceflow.vo.WaitListDetailVO;
import com.github.acer20246.resourceflow.vo.WaitlistVO;

public interface WaitlistService {
    WaitlistVO joinWaitlist(WaitlistDTO item, Long userId);

    PageResult<WaitListDetailVO> getMyWaitlists(WaitlistPageQueryDTO query, Long userId);

    /**
     * 管理员分页查询全部候补，可按状态、学号和创建时间区间过滤。
     */
    PageResult<WaitListDetailVO> getWaitlistsForAdmin(WaitlistAdminQueryDTO query);

    WaitListDetailVO getWaitlistDetails(Long waitlistId, Long userId);

    void cancelWaitlist(Long waitlistId, Long userId);

    /** 管理员取消任意用户的 WAITING 候补，仍使用条件更新防止并发重复流转。 */
    void cancelWaitlistForAdmin(Long waitlistId);

    Boolean promoteNext(Long slotId);

    int expireWaitlists();
}
