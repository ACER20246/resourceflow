package com.github.acer20246.resourceflow.common.redis;
import java.time.format.DateTimeFormatter;
import java.util.Objects;
import com.github.acer20246.resourceflow.entity.ResourceSlot;

import static java.time.format.DateTimeFormatter.ofPattern;

public final class ReservationKeys {

    private static final int MAX_REQUEST_ID_LEN = 64;
    private static final java.util.regex.Pattern REQUEST_ID_PATTERN = java.util.regex.Pattern.compile("^[a-zA-Z0-9_-]+$");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");
    /**
     * 创建 slotClaim(Long slotId)
     * @param slotId
     * @return
     */
    public static String slotClaim(Long slotId) {
        Objects.requireNonNull(slotId, "slotId must not be null");
        if(slotId <= 0) {
            throw new IllegalArgumentException("slotId must be positive");
        }
        return "slot:claim:" + slotId;
    }

    /**
     * 创建 slotFull(Long slotId)
     * @param slotId
     * @return
     */
    public static String slotFull(Long slotId) {
        Objects.requireNonNull(slotId, "slotId must not be null");
        if(slotId <= 0) {
            throw new IllegalArgumentException("slotId must be positive");
        }
        return "slot:full:" + slotId;
    }

    /** 幂等 key：reservation:idempotent:{userId}:{requestId} */
    public static String idempotent(Long userId, String requestId) {
        Objects.requireNonNull(userId, "userId must not be null");
        validateRequestId(requestId);
        return "reservation:idempotent:" + userId + ":" + requestId;
    }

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
