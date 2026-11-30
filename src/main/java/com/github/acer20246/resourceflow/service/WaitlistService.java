package com.github.acer20246.resourceflow.service;

import com.github.acer20246.resourceflow.common.result.PageResult;
import com.github.acer20246.resourceflow.dto.WaitlistDTO;
import com.github.acer20246.resourceflow.dto.WaitlistPageQueryDTO;
import com.github.acer20246.resourceflow.vo.WaitListDetailVO;
import com.github.acer20246.resourceflow.vo.WaitlistVO;

public interface WaitlistService {
    WaitlistVO joinWaitlist(WaitlistDTO item, Long aLong);

    PageResult<WaitlistVO> getMyWaitlists(WaitlistPageQueryDTO query, Long aLong);

    WaitListDetailVO getWaitlistDetails(Long waitlistId, Long aLong);

    void cancelWaitlist(Long waitlistId, Long aLong);

    Boolean promoteNext(Long slotId);

    int expireWaitlists();
}
