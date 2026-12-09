package com.github.acer20246.resourceflow.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;

/**
 * 预约链路的前置闸门。
 *
 * <p>承担三类 Redis 保护职责：
 * 1) 时段已满状态缓存（{@code slot:full}）；
 * 2) 短 TTL 排他抢占锁（{@code slot:claim}）；
 * 3) 请求幂等键（{@code reservation:idempotent}）。
 * 所有方法内部消化 Redis 异常并按 Fail-Open 降级放行，最终正确性始终由数据库约束保证。</p>
 */
@Slf4j
@Component
public class ReservationGuard {

    /** 幂等键：处理中标记，后接 owner token。 */
    private static final String IDEM_PROCESSING = "PROCESSING:";
    /** 幂等键：已完成标记，后接 reservationId。 */
    private static final String IDEM_DONE = "DONE:";
    /** 时段已满缓存占位值。 */
    private static final String SLOT_FULL_VALUE = "1";

    private final StringRedisTemplate redis;
    private final DefaultRedisScript<Long> compareAndDeleteScript;

    @Value("${resourceflow.reservation.redis.enabled:true}")
    private boolean enabled;
    /** 幂等键（DONE）过期时间（秒），覆盖当天重试窗口。 */
    @Value("${resourceflow.reservation.redis.idempotent-ttl-seconds:86400}")
    private long idempotentTtlSeconds;
    /** 短 TTL 排他抢占锁过期时间（秒）。 */
    @Value("${resourceflow.reservation.redis.claim-ttl-seconds:10}")
    private long claimTtlSeconds;
    /** 时段已满缓存过期时间（秒）。 */
    @Value("${resourceflow.reservation.redis.full-ttl-seconds:300}")
    private long fullTtlSeconds;
    /** 幂等键处理中（PROCESSING）的过期时间，单位秒。 */
    @Value("${resourceflow.reservation.redis.processing-ttl-seconds:60}")
    private long processingTtlSeconds;

    public ReservationGuard(StringRedisTemplate redis, @Qualifier("slotScript") DefaultRedisScript<Long> compareAndDeleteScript) {
        this.redis = redis;
        this.compareAndDeleteScript = compareAndDeleteScript;
    }

    /**
     * 时段排他抢占结果。
     */
    public enum ClaimResult {
        ACQUIRED,   // 成功抢占
        BUSY,       // 已被其他请求抢占
        DEGRADED    // Redis 异常或关闭，降级放行
    }

    /**
     * 幂等状态。
     */
    public enum IdemState {
        ACQUIRED,       // 成功获取处理权
        IN_PROGRESS,    // 同一请求正在处理中
        DONE,           // 已完成处理
        DEGRADED        // Redis 异常或关闭，降级放行
    }

    /**
     * 幂等结果。
     */
    public record IdemOutcome(IdemState state, Long reservationId) {
        static IdemOutcome acquired()    { return new IdemOutcome(IdemState.ACQUIRED, null); }
        static IdemOutcome inProgress()  { return new IdemOutcome(IdemState.IN_PROGRESS, null); }
        static IdemOutcome degraded()    { return new IdemOutcome(IdemState.DEGRADED, null); }
        static IdemOutcome done(Long id) { return new IdemOutcome(IdemState.DONE, id); }
    }

    /**
     * 生成持有者令牌。
     *
     * <p>令牌统一由 {@code userId:requestId} 组成，避免不同用户使用相同 requestId 时互相覆盖占位标记。</p>
     *
     * @param userId    用户 ID
     * @param requestId 请求幂等 ID
     * @return 持有者令牌
     */
    public static String token(Long userId, String requestId) {
        return userId + ":" + requestId;
    }

    /**
     * 检查时段是否已满。
     *
     * @param fullKey 时段已满缓存 key（{@code slot:full:{slotId}}）
     * @return true 表示已满，false 表示未命中、参数无效或 Redis 异常
     */
    public boolean isSlotFull(String fullKey) {
        if (!enabled || isBlank(fullKey)) {
            return false;
        }
        try {
            return Boolean.TRUE.equals(redis.hasKey(fullKey));
        } catch (RuntimeException e) {
            log.warn("检查时段已满缓存异常，降级放行: key={}, error={}", fullKey, e.toString());
            return false;
        }
    }

    /**
     * 标记时段已满，设置过期时间避免缓存永久残留。
     *
     * @param fullKey 时段已满缓存 key（{@code slot:full:{slotId}}）
     */
    public void markSlotFull(String fullKey) {
        if (!enabled || isBlank(fullKey) || fullTtlSeconds <= 0) {
            return;
        }
        try {
            redis.opsForValue().set(fullKey, SLOT_FULL_VALUE, Duration.ofSeconds(fullTtlSeconds));
            log.info("时段已满标记已写入: key={}, ttl={}s", fullKey, fullTtlSeconds);
        } catch (RuntimeException e) {
            log.warn("写入时段已满标记异常: key={}, error={}", fullKey, e.toString());
        }
    }

    /**
     * 清除时段已满标记，用于取消且无候补递补或管理员恢复时段可用时。
     *
     * @param fullKey 时段已满缓存 key（{@code slot:full:{slotId}}）
     */
    public void evictSlotFull(String fullKey) {
        if (!enabled || isBlank(fullKey)) {
            return;
        }
        try {
            redis.delete(fullKey);
            log.info("时段已满标记已清除: key={}", fullKey);
        } catch (RuntimeException e) {
            log.warn("清除时段已满标记异常: key={}, error={}", fullKey, e.toString());
        }
    }

    /**
     * 尝试获取幂等处理权。
     *
     * <p>成功时写入 {@code PROCESSING:token} 并返回 ACQUIRED；已有相同请求在处理返回 IN_PROGRESS；
     * 已处理完成（值为 {@code DONE:reservationId}）返回 DONE。Redis 关闭或异常时降级为 DEGRADED 放行，
     * 由数据库唯一约束兜底。</p>
     *
     * @param idemKey 幂等键
     * @param token   持有者令牌，通常由 {@link #token(Long, String)} 生成
     * @return 幂等判定结果
     */
    public IdemOutcome tryAcquire(String idemKey, String token) {
        if (!enabled || isBlank(idemKey) || isBlank(token) || processingTtlSeconds <= 0) {
            return IdemOutcome.degraded();
        }
        String holdValue = IDEM_PROCESSING + token;
        Duration ttl = Duration.ofSeconds(processingTtlSeconds);
        try {
            Boolean acquired = redis.opsForValue().setIfAbsent(idemKey, holdValue, ttl);
            if (Boolean.TRUE.equals(acquired)) {
                return IdemOutcome.acquired();
            }
            if (acquired == null) {
                log.warn("幂等键 setIfAbsent 返回 null，降级放行: key={}", idemKey);
                return IdemOutcome.degraded();
            }
            String existing = redis.opsForValue().get(idemKey);
            if (existing == null) {
                Boolean retried = redis.opsForValue().setIfAbsent(idemKey, holdValue, ttl);
                if (Boolean.TRUE.equals(retried)) {
                    return IdemOutcome.acquired();
                }
                if (retried == null) {
                    log.warn("幂等键重试 setIfAbsent 返回 null，降级放行: key={}", idemKey);
                    return IdemOutcome.degraded();
                }
                return IdemOutcome.inProgress();
            }
            if (existing.startsWith(IDEM_DONE)) {
                Long reservationId = parseReservationId(existing);
                if (reservationId != null) {
                    log.info("幂等键 {} 已标记为 DONE", idemKey);
                    return IdemOutcome.done(reservationId);
                }
                log.warn("幂等键 {} DONE 值损坏，降级放行: value={}", idemKey, existing);
                return IdemOutcome.degraded();
            }
            return IdemOutcome.inProgress();
        } catch (RuntimeException e) {
            log.error("幂等键 {} 处理时发生异常：{}", idemKey, e.toString());
            return IdemOutcome.degraded();
        }
    }

    /**
     * 尝试获取时段短 TTL 排他抢占锁，用于削峰，不承担最终正确性。
     *
     * @param claimKey 抢占锁键
     * @param token    持有者令牌
     * @return ACQUIRED 表示抢到；BUSY 表示已被其他请求占用；DEGRADED 表示 Redis 不可用已降级放行
     */
    public ClaimResult tryClaim(String claimKey, String token) {
        if (!enabled || isBlank(claimKey) || isBlank(token) || claimTtlSeconds <= 0) {
            return ClaimResult.DEGRADED;
        }
        try {
            Boolean ok = redis.opsForValue().setIfAbsent(claimKey, token, Duration.ofSeconds(claimTtlSeconds));
            if (Boolean.TRUE.equals(ok)) {
                return ClaimResult.ACQUIRED;
            }
            if (ok == null) {
                log.warn("排他锁 setIfAbsent 返回 null，降级放行: claimKey={}", claimKey);
                return ClaimResult.DEGRADED;
            }
            return ClaimResult.BUSY;
        } catch (RuntimeException e) {
            log.error("Redis 加锁异常 claimKey={}", claimKey, e);
            return ClaimResult.DEGRADED;
        }
    }

    /**
     * 通过 Lua 脚本原子比对持有者令牌后释放排他抢占锁，避免误删他人持有的锁。
     *
     * @param claimKey 抢占锁键
     * @param token    当前持有者令牌
     */
    public void releaseClaim(String claimKey, String token) {
        if (!enabled || isBlank(claimKey) || isBlank(token)) {
            return;
        }
        try {
            Long result = redis.execute(compareAndDeleteScript, List.of(claimKey), token);
            if (result == null || result == 0L) {
                log.warn("排他锁不存在或已不是持有者，无需释放: key={}, token={}", claimKey, token);
            }
        } catch (RuntimeException e) {
            log.error("释放排他锁时发生异常: key={}, token={}, error={}", claimKey, token, e.toString());
        }
    }

    /**
     * 标记幂等键为已完成，值设置为 {@code DONE:reservationId}，过期时间为 {@code idempotentTtlSeconds}。
     *
     * @param idemKey 幂等键
     * @param reservationId 预约 ID
     */
    public void markDone(String idemKey, Long reservationId) {
        if (!enabled || isBlank(idemKey) || reservationId == null || idempotentTtlSeconds <= 0) {
            return;
        }
        String doneValue = IDEM_DONE + reservationId;
        Duration ttl = Duration.ofSeconds(idempotentTtlSeconds);
        try {
            redis.opsForValue().set(idemKey, doneValue, ttl);
            log.info("幂等键 {} 已标记为 DONE，reservationId={}", idemKey, reservationId);
        } catch (RuntimeException e) {
            log.error("标记幂等键 {} 为 DONE 时发生异常：{}", idemKey, e.toString());
        }
    }

    /**
     * 通过 Lua 脚本原子比对处理中令牌后清除幂等键，处理失败时用于允许同一请求重试。
     *
     * @param idemKey 幂等键
     * @param token   当前持有者令牌
     */
    public void clear(String idemKey, String token) {
        if (!enabled || isBlank(idemKey) || isBlank(token)) {
            return;
        }
        try {
            Long result = redis.execute(compareAndDeleteScript, List.of(idemKey), IDEM_PROCESSING + token);
            if (result == null || result == 0L) {
                log.warn("处理中幂等键不存在或已不是持有者，无需清理: key={}, token={}", idemKey, token);
            }
        } catch (RuntimeException e) {
            log.error("清理幂等键 {} 时发生异常：{}", idemKey, e.toString());
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private static Long parseReservationId(String value) {
        try {
            return Long.parseLong(value.substring(IDEM_DONE.length()));
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
