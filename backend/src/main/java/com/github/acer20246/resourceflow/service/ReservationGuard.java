package com.github.acer20246.resourceflow.service;

import com.github.acer20246.resourceflow.chaos.ChaosManager;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;

/**
 * 预约链路 Redis 前置闸门（Fail-Open 降级，最终正确性由数据库约束保证）。
 * 负责时段已满缓存（slot:full）、短 TTL 抢占锁（slot:claim）和幂等键（reservation:idempotent）。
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
    @Value("${resourceflow.reservation.redis.enabled:true}")
    private boolean enabled;
    /** 幂等键（DONE）过期时间（秒），覆盖当天重试窗口。 */
    @Value("${resourceflow.reservation.redis.idempotent-ttl-seconds:86400}")
    private long idempotentTtlSeconds;
    /** 短 TTL 排他抢占锁过期时间（秒）。 */
    @Value("${resourceflow.reservation.redis.claim-ttl-seconds:10}")
    private long claimTtlSeconds;
    /** 时段已满缓存过期时间（秒）。 */
    @Value("${resourceflow.reservation.redis.full-ttl-seconds:60}")
    private long fullTtlSeconds;
    /** 幂等键处理中（PROCESSING）的过期时间，单位秒。 */
    @Value("${resourceflow.reservation.redis.processing-ttl-seconds:60}")
    private long processingTtlSeconds;
    private final StringRedisTemplate redis;
    private final DefaultRedisScript<Long> compareAndDeleteScript;
    private final DefaultRedisScript<String> enterScript;
    private final ChaosManager chaosManager;

    public ReservationGuard(
            StringRedisTemplate redis,
            @Qualifier("slotScript") DefaultRedisScript<Long> compareAndDeleteScript,
            @Qualifier("reservationEnterScript") DefaultRedisScript<String> enterScript,
            ChaosManager chaosManager) {
        this.redis = redis;
        this.compareAndDeleteScript = compareAndDeleteScript;
        this.enterScript = enterScript;
        this.chaosManager = chaosManager;
    }

    /** 进入预约链路的统一状态。 */
    public enum EnterState {
        /** 成功获取幂等处理权与时段抢占权。 */
        ACQUIRED,
        /** 幂等命中，请求已成功处理。 */
        DONE,
        /** 同一请求正在处理中。 */
        IN_PROGRESS,
        /** 时段已满。 */
        FULL,
        /** 时段已被其他请求抢占。 */
        BUSY,
        /** Redis 关闭、参数无效、异常或返回未知结果，降级放行。 */
        DEGRADED
    }

    /** 进入预约链路的统一结果。 */
    public record EnterOutcome(EnterState state, Long reservationId) {
        public static EnterOutcome acquired() {
            return new EnterOutcome(EnterState.ACQUIRED, null);
        }
        public static EnterOutcome done(Long reservationId) {
            return new EnterOutcome(EnterState.DONE, reservationId);
        }
        public static EnterOutcome inProgress() {
            return new EnterOutcome(EnterState.IN_PROGRESS, null);
        }
        public static EnterOutcome full() {
            return new EnterOutcome(EnterState.FULL, null);
        }
        public static EnterOutcome busy() {
            return new EnterOutcome(EnterState.BUSY, null);
        }
        public static EnterOutcome degraded() {
            return new EnterOutcome(EnterState.DEGRADED, null);
        }
    }

    /**
     * 生成幂等处理与时段抢占共用的持有者令牌。
     *
     * <p>令牌格式为 {@code userId:requestId}，将用户身份纳入所有权判定，避免不同用户
     * 使用相同 {@code requestId} 时互相清理或释放对方的 Redis 状态。</p>
     *
     * @param userId 用户 ID
     * @param requestId 客户端生成的幂等请求 ID
     * @return 用于锁与幂等键所有权校验的令牌
     */
    public static String token(Long userId, String requestId) {
        return userId + ":" + requestId;
    }

    /**
     * 在单次 Lua 脚本内原子完成幂等判定、时段已满拦截与抢占占位。
     *
     * <p>脚本返回成功准入、幂等完成、处理中、已满或繁忙等状态；Redis 被禁用、参数无效、
     * 脚本异常或返回值无法识别时均返回降级结果，由调用方继续走数据库兜底校验。</p>
     *
     * @param idemKey 用户与请求 ID 对应的幂等键
     * @param fullKey 时段已满标记键
     * @param claimKey 时段短期抢占锁键
     * @param token 当前请求的持有者令牌
     * @return 统一准入结果；幂等完成时附带原预约 ID，其余状态的预约 ID 为 {@code null}
     */
    public EnterOutcome tryEnter(String idemKey, String fullKey, String claimKey, String token) {
        if (!enabled || isBlank(idemKey) || isBlank(fullKey) || isBlank(claimKey) || isBlank(token) || processingTtlSeconds <= 0 || claimTtlSeconds <= 0) {
            return EnterOutcome.degraded();
        }
        try {
            if (chaosManager.isEnabled(ChaosManager.REDIS_TIMEOUT)) {
                throw new org.springframework.data.redis.RedisSystemException(
                        "Redis command timed out",
                        new io.lettuce.core.RedisCommandTimeoutException("Command timed out after 2000ms"));
            }
            String result = redis.execute(enterScript, List.of(idemKey, fullKey, claimKey), token,
                    String.valueOf(processingTtlSeconds), String.valueOf(claimTtlSeconds));
            if (result == null) {
                log.warn("准入脚本返回 null，降级放行: idemKey={}, fullKey={}, claimKey={}", idemKey, fullKey, claimKey);
                return EnterOutcome.degraded();
            }
            return switch (result) {
                case "ACQUIRED" -> EnterOutcome.acquired();
                case "IN_PROGRESS" -> EnterOutcome.inProgress();
                case "FULL" -> EnterOutcome.full();
                case "BUSY" -> EnterOutcome.busy();
                default -> {
                    if (result.startsWith(IDEM_DONE)) {
                        Long reservationId = parseReservationId(result);
                        if (reservationId != null) {
                            yield EnterOutcome.done(reservationId);
                        }
                        log.warn("准入脚本返回损坏的 DONE 值，降级放行: idemKey={}, result={}", idemKey, result);
                        yield EnterOutcome.degraded();
                    }
                    log.warn("准入脚本返回未知或无效结果，降级放行: idemKey={}, result={}", idemKey, result);
                    yield EnterOutcome.degraded();
                }
            };
        } catch (RuntimeException e) {
            log.warn("准入脚本执行异常，降级放行: idemKey={}, fullKey={}, claimKey={}, error={}",
                    idemKey, fullKey, claimKey, e.toString());
            return EnterOutcome.degraded();
        }
    }

    /**
     * 标记时段已满并设置过期时间，供后续请求在 Redis 层快速拦截。
     *
     * <p>Redis 禁用、键为空或 TTL 配置无效时跳过；写入异常仅记录日志，不影响数据库事实源。</p>
     *
     * @param fullKey 时段已满标记键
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
     * 清除时段已满标记，使已释放名额的时段可以重新通过前置闸门。
     *
     * <p>Redis 禁用或键为空时跳过；删除异常仅记录日志。</p>
     *
     * @param fullKey 时段已满标记键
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
     * 通过 Lua 脚本原子比对持有者令牌并释放时段抢占锁。
     *
     * <p>仅当前请求仍为锁持有者时才删除，避免误删其他请求在锁过期后重新获取的锁；
     * 锁不存在、所有权不匹配或 Redis 异常均不会向调用方抛出异常。</p>
     *
     * @param claimKey 时段短期抢占锁键
     * @param token 当前请求的持有者令牌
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
     * 将幂等键标记为已完成，值为 {@code DONE:reservationId}。
     *
     * <p>后续相同请求可直接读取原预约 ID，而无需再次执行预约写库流程；
     * Redis 禁用、参数无效或写入异常时跳过，不影响已提交的预约。</p>
     *
     * @param idemKey 用户与请求 ID 对应的幂等键
     * @param reservationId 已成功创建的预约 ID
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
     * 通过 Lua 脚本原子比对处理中令牌并清除幂等键，允许失败请求重新尝试。
     *
     * <p>只有当前请求仍持有 {@code PROCESSING:token} 标记时才删除，避免清理后续重试请求
     * 已重新建立的幂等状态；Redis 异常不会向调用方抛出。</p>
     *
     * @param idemKey 用户与请求 ID 对应的幂等键
     * @param token 当前请求的持有者令牌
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
