package com.github.acer20246.resourceflow.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** 生产默认开启定时任务，测试环境可关闭以避免后台任务污染并发断言。 */
@Configuration
@EnableScheduling
@ConditionalOnProperty(name = "resourceflow.scheduling.enabled", havingValue = "true", matchIfMissing = true)
public class SchedulingConfig {
}
