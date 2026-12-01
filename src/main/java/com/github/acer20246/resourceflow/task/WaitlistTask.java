package com.github.acer20246.resourceflow.task;

import com.github.acer20246.resourceflow.service.WaitlistService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@RequiredArgsConstructor
@Component
@Slf4j
public class WaitlistTask {
    private final WaitlistService waitlistService;

    @Scheduled(fixedDelay = 1000 * 60 * 10) // 10分钟执行一次
    public void expiredWaitlists() {
        int total = waitlistService.expireWaitlists();
        log.info("处理了 {} 个过期等待列表项", total);
    }
}
