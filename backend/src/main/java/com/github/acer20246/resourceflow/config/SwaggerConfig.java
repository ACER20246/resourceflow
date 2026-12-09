package com.github.acer20246.resourceflow.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * OpenAPI 文档配置：声明全局 Bearer JWT 认证方式，便于在 Swagger UI 中调试受保护接口。
 */
@Configuration
public class SwaggerConfig {

    /**
     * 构建 OpenAPI 文档描述，并将 Bearer JWT 安全方案应用到全部接口。
     *
     * @return OpenAPI 配置对象
     */
    @Bean
    public OpenAPI customOpenAPI() {
        // 1. 创建一个 Bearer JWT 类型的安全方案
        SecurityScheme bearerScheme = new SecurityScheme()
                .type(SecurityScheme.Type.HTTP) // 类型为 HTTP
                .scheme("bearer")               // 方案为 bearer
                .bearerFormat("JWT");           // 格式为 JWT

        return new OpenAPI()
                // 2. 将安全方案应用到全局（所有接口）
                .addSecurityItem(new SecurityRequirement().addList("Bearer Authentication"))
                // 3. 注册这个安全方案，并给它起个名字（如 "Bearer Authentication"）
                .components(new Components().addSecuritySchemes("Bearer Authentication", bearerScheme))
                .info(new Info().title("My REST API").version("1.0"));
    }
}