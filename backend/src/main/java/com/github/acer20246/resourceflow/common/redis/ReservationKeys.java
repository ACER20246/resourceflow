package com.github.acer20246.resourceflow.common.redis;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * 预约相关 Redis 键的构造工具，统一键名格式并校验入参。
 *
 * <p>键名规则集中在此处维护，避免各业务代码拼写出不一致的键。</p>
 */
public final class ReservationKeys {

    private static final int MAX_REQUEST_ID_LEN = 64;
    private static final Pattern REQUEST_ID_PATTERN = Pattern.compile("^[a-zA-Z0-9_-]+$");
    /**
     * 构造时段短期抢占锁键，格式为 {@code slot:claim:{slotId}}。
     *
     * @param slotId 时段 ID，必须为正数
     * @return 时段抢占锁的 Redis 键
     * @throws NullPointerException 当时段 ID 为 {@code null} 时抛出
     * @throws IllegalArgumentException 当时段 ID 不为正数时抛出
     */
    public static String slotClaim(Long slotId) {
        Objects.requireNonNull(slotId, "slotId must not be null");
        if(slotId <= 0) {
            throw new IllegalArgumentException("slotId must be positive");
        }
        return "slot:claim:" + slotId;
    }

    /**
     * 构造时段已满标记键，格式为 {@code slot:full:{slotId}}。
     *
     * @param slotId 时段 ID，必须为正数
     * @return 时段已满标记的 Redis 键
     * @throws NullPointerException 当时段 ID 为 {@code null} 时抛出
     * @throws IllegalArgumentException 当时段 ID 不为正数时抛出
     */
    public static String slotFull(Long slotId) {
        Objects.requireNonNull(slotId, "slotId must not be null");
        if(slotId <= 0) {
            throw new IllegalArgumentException("slotId must be positive");
        }
        return "slot:full:" + slotId;
    }

    /**
     * 构造用户级预约幂等键，格式为 {@code reservation:idempotent:{userId}:{requestId}}。
     *
     * @param userId 用户 ID，不能为 {@code null}
     * @param requestId 客户端幂等请求 ID
     * @return 用户与请求对应的 Redis 幂等键
     * @throws NullPointerException 当用户 ID 为 {@code null} 时抛出
     * @throws IllegalArgumentException 当请求 ID 为空、超长或包含非法字符时抛出
     */
    public static String idempotent(Long userId, String requestId) {
        Objects.requireNonNull(userId, "userId must not be null");
        validateRequestId(requestId);
        return "reservation:idempotent:" + userId + ":" + requestId;
    }

    /**
     * 校验客户端幂等请求 ID 是否可安全用于 Redis 键。
     *
     * <p>请求 ID 必须非空、长度不超过 64 个字符，且仅包含字母、数字、下划线和短横线。</p>
     *
     * @param requestId 待校验的客户端请求 ID
     * @throws IllegalArgumentException 当请求 ID 为空、超长或包含非法字符时抛出
     */
    public static void validateRequestId(String requestId) {
        if (requestId == null || requestId.isEmpty()) {
            throw new IllegalArgumentException("requestId must not be empty");
        }
        if (requestId.length() > MAX_REQUEST_ID_LEN) {
            throw new IllegalArgumentException("requestId too long, max " + MAX_REQUEST_ID_LEN);
        }
        if (!REQUEST_ID_PATTERN.matcher(requestId).matches()) {
            throw new IllegalArgumentException("requestId contains illegal characters: " + requestId);
        }
    }
}
