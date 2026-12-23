package com.github.acer20246.resourceflow.config;

import com.github.acer20246.resourceflow.common.enums.ErrorCode;
import com.github.acer20246.resourceflow.common.filter.JwtAuthenticationFilter;
import com.github.acer20246.resourceflow.common.result.Result;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * Spring Security 配置：采用无状态 JWT 认证，定义公开接口、管理员接口及统一的 401/403 响应。
 */
@Configuration
@EnableWebSecurity
@RequiredArgsConstructor
public class SecurityConfig {
    /**
     * 安全过滤器链的响应不经过 MVC 的消息转换器，这里用 Jackson 3 直接序列化，
     * 保证与 {@link Result} 的字段名、类型完全一致。
     */
    private static final JsonMapper JSON_MAPPER = JsonMapper.builder().build();

    private final JwtAuthenticationFilter jwtAuthenticationFilter;

    /**
     * 配置无状态 JWT 安全过滤器链与路径授权规则。
     *
     * @param http Spring Security 的 HTTP 安全构建器
     * @return 构建完成的安全过滤器链
     * @throws Exception 当过滤器链配置失败时抛出
     */
    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {

        http
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session->
                        session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/api/auth/login", "/api/auth/register",
                                "/api/categories/**", "/api/resources/**", "/swagger-ui/**",
                                "/v3/api-docs/**","/webjars/**","/favicon.ico","/doc.html",
                                "/actuator/health","/api/chaos/**").permitAll()
                        .requestMatchers("/api/admin/**").hasRole("ADMIN")
                        .anyRequest().authenticated()
                )
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class)

                .exceptionHandling(exception -> exception
                        .authenticationEntryPoint(unauthorizedEntryPoint())
                        .accessDeniedHandler(accessDeniedHandler())
                )
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable);
        return http.build();
    }


    /**
     * 处理未登录或令牌失效的请求。
     *
     * @return 返回统一 401 响应体的认证入口点
     */
    @Bean
    public AuthenticationEntryPoint unauthorizedEntryPoint() {
        return (request, response, authException) -> writeError(response, ErrorCode.UNAUTHORIZED);
    }

    /**
     * 处理已登录但权限不足的请求。
     *
     * @return 返回统一 403 响应体的访问拒绝处理器
     */
    @Bean
    public AccessDeniedHandler accessDeniedHandler() {
        return (request, response, accessDeniedException) -> writeError(response, ErrorCode.FORBIDDEN);
    }

    /**
     * 安全过滤器链发生在 Controller 之外，不会经过 {@code @RestControllerAdvice}，
     * 因此这里必须手动写出与全局一致的响应结构（code/message/data/traceId）。
     */
    private void writeError(HttpServletResponse response, ErrorCode errorCode) throws IOException {
        response.setStatus(errorCode.getHttpStatus().value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        JSON_MAPPER.writeValue(response.getWriter(), Result.error(errorCode));
    }
}
