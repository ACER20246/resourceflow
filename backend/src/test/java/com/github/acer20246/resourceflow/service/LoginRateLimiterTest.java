package com.github.acer20246.resourceflow.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Collections;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LoginRateLimiterTest {

    @Mock
    private StringRedisTemplate redis;

    @Mock
    private DefaultRedisScript<Long> rateLimitScript;

    private LoginRateLimiter limiter;

    @BeforeEach
    void setUp() {
        limiter = new LoginRateLimiter(redis, rateLimitScript);
        ReflectionTestUtils.setField(limiter, "enabled", true);
    }

    @Test
    @DisplayName("限流关闭时跳过 Redis 直接放行")
    void checkSkipsRedisWhenDisabled() {
        ReflectionTestUtils.setField(limiter, "enabled", false);

        assertThat(limiter.check("10.0.0.1", "Lisi")).isTrue();
        verify(redis, never()).execute(any(), anyList(), any());
    }

    @Test
    @DisplayName("IP 与用户均未超限时放行，且用户名按去空格小写归一化")
    void checkAllowsWithinLimitsAndNormalizesUsername() {
        when(redis.execute(rateLimitScript, Collections.singletonList("login:ip:10.0.0.1"), "60")).thenReturn(1L);
        when(redis.execute(rateLimitScript, Collections.singletonList("login:user:lisi:ip:10.0.0.1"), "60")).thenReturn(5L);

        assertThat(limiter.check("10.0.0.1", "  LiSi ")).isTrue();
        verify(redis).execute(rateLimitScript, Collections.singletonList("login:ip:10.0.0.1"), "60");
        verify(redis).execute(rateLimitScript, Collections.singletonList("login:user:lisi:ip:10.0.0.1"), "60");
    }

    @Test
    @DisplayName("IP 维度超过 30 次直接拒绝，不再查询用户键")
    void checkRejectsWhenIpLimitExceeded() {
        when(redis.execute(rateLimitScript, Collections.singletonList("login:ip:10.0.0.1"), "60")).thenReturn(31L);

        assertThat(limiter.check("10.0.0.1", "lisi")).isFalse();
        verify(redis, never()).execute(rateLimitScript, Collections.singletonList("login:user:lisi:ip:10.0.0.1"), "60");
    }

    @Test
    @DisplayName("同一 IP + 用户名超过 5 次时拒绝")
    void checkRejectsWhenUserLimitExceeded() {
        when(redis.execute(rateLimitScript, Collections.singletonList("login:ip:10.0.0.1"), "60")).thenReturn(6L);
        when(redis.execute(rateLimitScript, Collections.singletonList("login:user:lisi:ip:10.0.0.1"), "60")).thenReturn(6L);

        assertThat(limiter.check("10.0.0.1", "lisi")).isFalse();
    }

    @Test
    @DisplayName("Redis 异常时 Fail-Open 降级放行")
    void checkFailsOpenWhenRedisThrows() {
        when(redis.execute(rateLimitScript, Collections.singletonList("login:ip:10.0.0.1"), "60"))
                .thenThrow(new RedisConnectionFailureException("redis down"));

        assertThat(limiter.check("10.0.0.1", "lisi")).isTrue();
    }
}
