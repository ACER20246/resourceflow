package com.github.acer20246.resourceflow.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** 默认开启定时任务；测试环境可通过 {@code resourceflow.scheduling.enabled=false} 关闭，避免后台任务干扰并发断言。 */
@Configuration
@EnableScheduling
@ConditionalOnProperty(name = "resourceflow.scheduling.enabled", havingValue = "true", matchIfMissing = true)
public class SchedulingConfig {
}
