package com.github.acer20246.resourceflow.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * 密码加密配置，提供全局共享的 PasswordEncoder。
 */
@Configuration
public class PasswordConfig {
    /**
     * 使用 Spring Security 的委托式编码器，支持带算法前缀的密码格式。
     *
     * @return 密码编码器
     */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }
}
