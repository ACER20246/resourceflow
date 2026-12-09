package com.github.acer20246.resourceflow.task;

import com.github.acer20246.resourceflow.service.ResourceSlotService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 资源时段定时任务。
 *
 * <p>负责过期时段状态收敛和未来时段批量生成。</p>
 */
@RequiredArgsConstructor
@Component
@Slf4j
public class ResourceSlotTask {
    private final ResourceSlotService resourceSlotService;

    /**
     * 处理已结束时段，将已过结束时间的 AVAILABLE/FULL 时段收敛为 EXPIRED。
     *
     * <p>循环分批处理直到没有可处理数据；上一次执行结束后间隔 10 分钟再次触发。</p>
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

    /**
     * 为所有启用资源生成未来某一天的时段。
     *
     * <p>目标日期为当前日期加上配置的提前天数，时段按配置模板切分；
     * 每天中午 12 点触发一次。</p>
     */
    @Scheduled(cron = "0 0 12 * * ?") // 每天中午执行一次
    public void generateResourceSlots() {
        int total = resourceSlotService.generateResourceSlots();
        log.info("生成了 {} 个资源时段", total);
    }
}
