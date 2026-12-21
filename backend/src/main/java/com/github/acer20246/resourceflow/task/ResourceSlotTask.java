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
     * 循环分批将已结束的 {@code AVAILABLE} 或 {@code FULL} 时段收敛为 {@code EXPIRED}。
     *
     * <p>单次服务调用只处理一批，此处循环到没有可处理记录，避免一次加载过多数据。</p>
     */
    @Scheduled(fixedDelay = 1000 * 60 * 10)
    public void expiredSlots() {
        int total = 0;
        int handled;
        while ((handled = resourceSlotService.expireResourceSlots()) > 0) {
            total += handled;
        }
        log.info("处理了 {} 个过期时段", total);
    }

    /**
     * 每日中午 12 点按配置模板幂等补齐未来窗口内缺失的时段。
     */
    @Scheduled(cron = "0 0 12 * * ?")
    public void generateResourceSlots() {
        int total = resourceSlotService.generateResourceSlots();
        log.info("生成了 {} 个资源时段", total);
    }
}
