package com.github.acer20246.resourceflow.common.redis;
import java.time.format.DateTimeFormatter;
import java.util.Objects;
import com.github.acer20246.resourceflow.entity.ResourceSlot;

import static java.time.format.DateTimeFormatter.ofPattern;

/**
 * 预约相关 Redis 键的构造工具，统一键名格式并校验入参。
 *
 * <p>键名规则集中在此处维护，避免各业务代码拼写出不一致的键。</p>
 */
public final class ReservationKeys {

    private static final int MAX_REQUEST_ID_LEN = 64;
    private static final java.util.regex.Pattern REQUEST_ID_PATTERN = java.util.regex.Pattern.compile("^[a-zA-Z0-9_-]+$");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");
    /**
     * 构造时段抢占锁的键：{@code slot:claim:{slotId}}。
     *
     * @param slotId 时段 ID，必须为正数
     * @return Redis 键
     * @throws IllegalArgumentException slotId 为空或非正数时抛出
     */
    public static String slotClaim(Long slotId) {
        Objects.requireNonNull(slotId, "slotId must not be null");
        if(slotId <= 0) {
            throw new IllegalArgumentException("slotId must be positive");
        }
        return "slot:claim:" + slotId;
    }

    /**
     * 构造时段已满标记的键：{@code slot:full:{slotId}}。
     *
     * @param slotId 时段 ID，必须为正数
     * @return Redis 键
     * @throws IllegalArgumentException slotId 为空或非正数时抛出
     */
    public static String slotFull(Long slotId) {
        Objects.requireNonNull(slotId, "slotId must not be null");
        if(slotId <= 0) {
            throw new IllegalArgumentException("slotId must be positive");
        }
        return "slot:full:" + slotId;
    }

    /**
     * 构造预约幂等键：{@code reservation:idempotent:{userId}:{requestId}}。
     *
     * @param userId    用户 ID
     * @param requestId 客户端请求标识，需符合校验规则
     * @return Redis 键
     * @throws IllegalArgumentException userId 为空或 requestId 非法时抛出
     */
    public static String idempotent(Long userId, String requestId) {
        Objects.requireNonNull(userId, "userId must not be null");
        validateRequestId(requestId);
        return "reservation:idempotent:" + userId + ":" + requestId;
    }

    /**
     * 校验 requestId：不能为空、长度不超过 64，且只能包含字母、数字、下划线和短横线。
     *
     * @param requestId 客户端请求标识
     * @throws IllegalArgumentException 不满足校验规则时抛出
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
