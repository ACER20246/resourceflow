package com.github.acer20246.resourceflow.service;

import com.github.acer20246.resourceflow.chaos.ChaosManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;

@ActiveProfiles({"dev","test"})
@ExtendWith(MockitoExtension.class)
class ReservationGuardTest {

    @Mock
    StringRedisTemplate redis;
    @Mock
    DefaultRedisScript<Long> compareAndDeleteScript;
    @Mock
    DefaultRedisScript<String> enterScript;
    @Mock
    ChaosManager chaosManager;
    ReservationGuard guard;

    @BeforeEach
    void setUp() {
        guard = new ReservationGuard(redis, compareAndDeleteScript, enterScript, chaosManager);
        ReflectionTestUtils.setField(guard, "enabled", true);
        ReflectionTestUtils.setField(guard, "processingTtlSeconds", 60L);
        ReflectionTestUtils.setField(guard, "claimTtlSeconds", 10L);
    }

    @Test
    void tryEnter_degrades_when_redis_down() {
        when(redis.execute(eq(enterScript), anyList(), any(), any(), any()))
                .thenThrow(new RedisConnectionFailureException("down"));

        ReservationGuard.EnterOutcome outcome = guard.tryEnter("idem", "full", "claim", "t");

        assertEquals(ReservationGuard.EnterState.DEGRADED, outcome.state());
        assertNull(outcome.reservationId());
    }

    @Test
    void releaseClaim_never_throws() {
        doThrow(new RedisConnectionFailureException("down"))
                .when(redis).execute(any(), anyList(), any());
        assertDoesNotThrow(() -> guard.releaseClaim("k", "t"));
    }
}
