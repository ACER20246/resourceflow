package com.github.acer20246.resourceflow.config;

import com.github.acer20246.resourceflow.service.ResourceSlotService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** 默认开启定时任务；测试环境可通过 {@code resourceflow.scheduling.enabled=false} 关闭，避免后台任务干扰并发断言。 */
@Slf4j
@Configuration
@EnableScheduling
@ConditionalOnProperty(name = "resourceflow.scheduling.enabled", havingValue = "true", matchIfMissing = true)
public class SchedulingConfig {

    /**
     * 在应用启动后幂等补齐未来窗口内缺失的预约时段。
     *
     * <p>补齐失败仅记录警告，不阻止应用启动，后续可由定时任务或管理员手动触发。</p>
     *
     * @param resourceSlotService 时段服务，用于生成默认窗口时段
     * @return 应用启动后执行的补齐任务
     */
    @Bean
    public ApplicationRunner resourceSlotWarmupRunner(ResourceSlotService resourceSlotService) {
        return args -> {
            try {
                int created = resourceSlotService.generateResourceSlots();
                log.info("启动补齐预约时段完成: 新增 {} 个时段", created);
            } catch (RuntimeException e) {
                log.warn("启动补齐预约时段失败，等待定时任务或手动触发补齐", e);
            }
        };
    }
}
