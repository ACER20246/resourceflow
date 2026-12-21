package com.github.acer20246.resourceflow;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

/**
 * 应用启动入口，负责引导 Spring Boot 容器加载全部配置与业务组件。
 */
@SpringBootApplication
public class ResourceflowApplication {
    public static void main(String[] args) {
        SpringApplication.run(ResourceflowApplication.class, args);
    }
}
