package com.github.acer20246.resourceflow.task;

import com.github.acer20246.resourceflow.service.ResourceSlotService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@RequiredArgsConstructor
@Component
@Slf4j
public class ResourceSlotTask {
    private final ResourceSlotService resourceSlotService;

    /**
     * 处理已结束时段，将已过结束时间的 AVAILABLE/FULL 时段收敛为 EXPIRED。
     */
    @Scheduled(fixedDelay = 1000 * 60 * 10) // 10分钟执行一次
    public void expiredSlots() {
        int total = 0;
        int handled;
        while ((handled = resourceSlotService.expireResourceSlots()) > 0) {
            total += handled;
        }
        log.info("处理了 {} 个过期时段", total);
    }
    @Scheduled(cron = "0 0 12 * * ?") // 每天中午执行一次
    public void generateResourceSlots() {
        int total = resourceSlotService.generateResourceSlots();
        log.info("生成了 {} 个资源时段", total);
    }
}
