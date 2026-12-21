package com.github.acer20246.resourceflow.service;

import com.github.acer20246.resourceflow.common.enums.OutboxEventStatus;
import com.github.acer20246.resourceflow.common.filter.TraceIdFilter;
import com.github.acer20246.resourceflow.entity.OutboxEvent;
import com.github.acer20246.resourceflow.mapper.OutboxEventMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class OutboxService {
    private final OutboxEventMapper outboxEventMapper;
    private final ObjectMapper objectMapper;

    /**
     * 发布本地消息表 Outbox 中的待发送事件。
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void publish(String eventKey, String eventType, Map<String,Object> payload) {
        Map<String,Object> body = new LinkedHashMap<>(payload);
        // 将 traceId 放入 payload 中，确保消息发送时携带 traceId
        body.putIfAbsent("traceId", TraceIdFilter.getTraceId());

        // 创建 OutboxEvent 实体
        OutboxEvent outboxEvent = new OutboxEvent();
        outboxEvent.setEventKey(eventKey);
        outboxEvent.setEventType(eventType);
        outboxEvent.setPayload(objectMapper.writeValueAsString(body));
        outboxEvent.setStatus(OutboxEventStatus.PENDING);
        outboxEvent.setRetryCount(0);
        outboxEvent.setCreatedAt(LocalDateTime.now());
        outboxEvent.setUpdatedAt(LocalDateTime.now());
        outboxEvent.setNextRetryAt(LocalDateTime.now());

        // 保存到数据库
        outboxEventMapper.insert(outboxEvent);
    }
}
