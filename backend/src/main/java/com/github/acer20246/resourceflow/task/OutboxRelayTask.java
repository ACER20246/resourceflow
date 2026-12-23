package com.github.acer20246.resourceflow.task;

import com.github.acer20246.resourceflow.chaos.ChaosManager;
import com.github.acer20246.resourceflow.entity.OutboxEvent;
import com.github.acer20246.resourceflow.entity.UserNotification;
import com.github.acer20246.resourceflow.mapper.OutboxEventMapper;
import com.github.acer20246.resourceflow.mapper.UserNotificationMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * Outbox定时任务。
 */
@RequiredArgsConstructor
@Component
@Slf4j

public class OutboxRelayTask {
    /**
     * 每批处理的最大事件数。
     */
    private static final int BATCH_SIZE = 100;
    /**
     * 最大重试次数，避免无限循环。
     */
    private static final int MAX_RETRY = 5;
    private final OutboxEventMapper outboxEventMapper;
    private final UserNotificationMapper notificationMapper;
    private final ObjectMapper objectMapper;
    private final TransactionTemplate transactionTemplate;
    private final ChaosManager chaosManager;

    /**
     * 周期性将 Outbox 中的事件转发到通知表。
     */
    @Scheduled(fixedDelay = 3000)
    public void relay(){
        List<OutboxEvent> events = outboxEventMapper.selectPending(BATCH_SIZE);
        if( events==null || events.isEmpty()) return;
        for(OutboxEvent event:events)
            processOneEvent(event);
    }

    private void processOneEvent(OutboxEvent event){
        Map<String,Object> payload;
        try{
            payload = objectMapper.readValue(event.getPayload(), Map.class);
        } catch (Exception e) {
            log.error("Outbox payload非法，置为DEAD: {}", event.getEventKey(), e);
            outboxEventMapper.markDead(event.getEventId());
            return;
        }
        Object traceId = payload.get("traceId");
        if (traceId != null && !String.valueOf(traceId).isBlank()) {
            MDC.put("traceId", String.valueOf(traceId));
        }

        try{
            transactionTemplate.executeWithoutResult(status ->{
                deliver(event,payload);
                outboxEventMapper.markSent(event.getEventId());
            });
            log.debug("Outbox事件转发成功: {}", event.getEventKey());
        }catch(Exception e){
            int retry = event.getRetryCount() + 1;
            if(retry >= MAX_RETRY){
                log.error("Outbox事件转发失败，达到最大重试次数，置为DEAD: {}", event.getEventKey(), e);
                outboxEventMapper.markDead(event.getEventId());
            } else {
                long delaySeconds = 30L * retry;
                log.warn("Outbox事件转发失败，重试次数 {}，将在 {} 秒后重试: {}", retry, delaySeconds, event.getEventKey(), e);
                outboxEventMapper.markRetry(event.getEventId(), retry, LocalDateTime.now().plusSeconds(delaySeconds));
            }
        }finally {
            MDC.remove("traceId");
        }
    }

    private void deliver(OutboxEvent event, Map<String, Object> payload) {
        if (chaosManager.isEnabled(ChaosManager.OUTBOX_BACKLOG)) {
            throw new IllegalStateException("通知下游通道异常，Outbox 投递失败: eventKey=" + event.getEventKey());
        }
        Long userId = payload.get("userId") instanceof Number n ? n.longValue() : null;
        if(userId == null) throw new IllegalArgumentException("缺少 userId");

        String content = switch (event.getEventType()) {
            case "WAITLIST_PROMOTED" -> {
                String resourceId = requireText(payload, "resourceId");
                String slotDate = requireText(payload, "slotDate");
                String startTime = optionalText(payload, "startTime");
                String endTime = optionalText(payload, "endTime");
                String timeSummary = (!startTime.isEmpty() && !endTime.isEmpty())
                        ? slotDate + " " + startTime + "-" + endTime
                        : slotDate;
                yield "您已成功递补研修室 %s（%s），请按时签到。".formatted(resourceId, timeSummary);
            }
            case "RESERVATION_EXPIRED" -> {
                String reservationId = requireText(payload, "reservationId");
                yield "您预约的研修室（预约号 %s）未按时签到，已自动释放。".formatted(reservationId);
            }
            default -> throw new IllegalStateException("未知事件类型: " + event.getEventType());
        };
        String title = "WAITLIST_PROMOTED".equals(event.getEventType()) ? "候补递补成功" : "预约已过期";
        UserNotification n = new UserNotification();
        n.setUserId(userId);
        n.setEventKey(event.getEventKey());
        n.setType(event.getEventType());
        n.setTitle(title);
        n.setContent(content);
        n.setIsRead(0);
        n.setCreatedAt(LocalDateTime.now());
        try {
            notificationMapper.insert(n);
        } catch (DuplicateKeyException ignored) {
            log.debug("通知已存在，幂等忽略: eventKey={}", event.getEventKey());
        }
    }
    private String requireText(Map<String, Object> payload, String key) {
        Object value = payload.get(key);
        if (value == null || String.valueOf(value).isBlank()) {
            throw new IllegalArgumentException("缺少字段: " + key);
        }
        return String.valueOf(value);
    }

    private String optionalText(Map<String, Object> payload, String key) {
        Object value = payload.get(key);
        return value == null ? "" : String.valueOf(value).trim();
    }
}
