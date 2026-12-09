package com.github.acer20246.resourceflow.config;

import com.github.acer20246.resourceflow.common.enums.ErrorCode;
import com.github.acer20246.resourceflow.common.filter.JwtAuthenticationFilter;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import tools.jackson.databind.json.JsonMapper;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/**
 * 安全过滤器链直接写响应，绕过了 {@code @RestControllerAdvice}，
 * 这里锁定它输出的结构与字段名必须和 {@code Result} 一致。
 */
class SecurityConfigTest {

    private static final JsonMapper JSON_MAPPER = JsonMapper.builder().build();

    private final SecurityConfig securityConfig = new SecurityConfig(mock(JwtAuthenticationFilter.class));

    @Test
    @DisplayName("未认证响应：401 + COMMON_0002 + 统一字段")
    @SuppressWarnings("unchecked")
    void unauthorizedResponseUsesUnifiedContract() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();

        securityConfig.unauthorizedEntryPoint().commence(
                new MockHttpServletRequest(), response, new InsufficientAuthenticationException("no token"));

        assertThat(response.getStatus()).isEqualTo(401);
        assertThat(response.getContentType()).contains("application/json");
        Map<String, Object> body = JSON_MAPPER.readValue(response.getContentAsString(), Map.class);
        assertThat(body).containsEntry("code", ErrorCode.UNAUTHORIZED.getCode());
        assertThat(body).containsEntry("message", ErrorCode.UNAUTHORIZED.getMessage());
        assertThat(body).containsKeys("data", "traceId");
    }

    @Test
    @DisplayName("无权限响应：403 + COMMON_0003 + 统一字段")
    @SuppressWarnings("unchecked")
    void forbiddenResponseUsesUnifiedContract() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();

        securityConfig.accessDeniedHandler().handle(
                new MockHttpServletRequest(), response, new AccessDeniedException("forbidden"));

        assertThat(response.getStatus()).isEqualTo(403);
        Map<String, Object> body = JSON_MAPPER.readValue(response.getContentAsString(), Map.class);
        assertThat(body).containsEntry("code", ErrorCode.FORBIDDEN.getCode());
        assertThat(body).containsEntry("message", ErrorCode.FORBIDDEN.getMessage());
        assertThat(body).containsKeys("data", "traceId");
    }
}
