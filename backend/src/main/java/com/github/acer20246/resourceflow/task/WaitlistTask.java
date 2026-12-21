package com.github.acer20246.resourceflow.task;

import com.github.acer20246.resourceflow.service.WaitlistService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 候补过期清理任务。
 *
 * <p>周期性把所关联时段已开始的 WAITING 候补置为过期，并释放其占位，
 * 防止过期记录阻塞用户重新排队。</p>
 */
@RequiredArgsConstructor
@Component
@Slf4j
public class WaitlistTask {
    private final WaitlistService waitlistService;

    /**
     * 周期性清理关联时段已开始的 {@code WAITING} 候补，并释放其活跃键占位。
     */
    @Scheduled(fixedDelay = 1000 * 60 * 10)
    public void expiredWaitlists() {
        int total = waitlistService.expireWaitlists();
        log.info("处理了 {} 个过期等待列表项", total);
    }
}
