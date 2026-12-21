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
     * 构建 OpenAPI 文档描述，并全局应用 Bearer JWT 认证方案。
     *
     * @return 包含基础信息和全局安全要求的 OpenAPI 配置
     */
    @Bean
    public OpenAPI customOpenAPI() {
        SecurityScheme bearerScheme = new SecurityScheme()
                .type(SecurityScheme.Type.HTTP)
                .scheme("bearer")
                .bearerFormat("JWT");

        return new OpenAPI()
                .addSecurityItem(new SecurityRequirement().addList("Bearer Authentication"))
                .components(new Components().addSecuritySchemes("Bearer Authentication", bearerScheme))
                .info(new Info().title("ResourceFlow API").version("1.0"));
    }
}