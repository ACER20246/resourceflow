package com.github.acer20246.resourceflow.task;

import com.github.acer20246.resourceflow.common.enums.OutboxEventStatus;
import com.github.acer20246.resourceflow.entity.OutboxEvent;
import com.github.acer20246.resourceflow.entity.UserNotification;
import com.github.acer20246.resourceflow.mapper.OutboxEventMapper;
import com.github.acer20246.resourceflow.mapper.UserNotificationMapper;
import com.github.acer20246.resourceflow.service.ReservationService;
import com.github.acer20246.resourceflow.service.WaitlistService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.reset;

/**
 * 递补事务回滚与 Outbox 通知链路真库集成测试。
 *
 * <p>覆盖：递补最后一步写 Outbox 失败时预约、容量、候补状态整体回滚；同一 PENDING 事件
 * 被重复消费只生成一条通知；通知写入失败后事件重试并在达到上限后进入死信。</p>
 *
 * <p>纯 Mock 单元测试无法验证这些数据库事务边界，因此这里直连 {@code resourceflow_test}
 * 的 MySQL。测试依赖 {@code dev,test} profile，且定时任务已关闭，所有 relay 均由测试显式触发。</p>
 */
@SpringBootTest
@ActiveProfiles({"dev", "test"})
class PromotionOutboxIntegrationTest {

    private static final long RESOURCE_ID = 9601L;
    private static final long SLOT_ID = 9601L;
    private static final long WAITLIST_USER_ID = 9602L;
    private static final long NOTIFY_USER_ID = 9603L;
    private static final long CATEGORY_ID = 96L;

    @Autowired
    private WaitlistService waitlistService;
    @Autowired
    private ReservationService reservationService;
    @Autowired
    private OutboxRelayTask outboxRelayTask;
    @Autowired
    private OutboxEventMapper outboxEventMapper;
    @Autowired
    private JdbcTemplate jdbc;

    @MockitoSpyBean
    private UserNotificationMapper userNotificationMapper;

    @BeforeEach
    void setUp() {
        jdbc.update("DELETE FROM user_notification");
        jdbc.update("DELETE FROM outbox_event");
        jdbc.update("DELETE FROM reservation WHERE slot_id = ?", SLOT_ID);
        jdbc.update("DELETE FROM waitlist WHERE slot_id = ?", SLOT_ID);
        jdbc.update("DELETE FROM resource_slot WHERE slot_id = ?", SLOT_ID);
        jdbc.update("DELETE FROM resource WHERE resource_id = ?", RESOURCE_ID);
        jdbc.update("DELETE FROM `user` WHERE user_id IN (?, ?)", WAITLIST_USER_ID, NOTIFY_USER_ID);

        jdbc.update("INSERT INTO category(category_id, name, status) VALUES (?, 'Outbox集成测试分类', 'ENABLED') "
                + "ON DUPLICATE KEY UPDATE name = 'Outbox集成测试分类', status = 'ENABLED'", CATEGORY_ID);
        jdbc.update("INSERT INTO resource(resource_id, category_id, name, location, capacity, status) "
                + "VALUES (?, ?, 'Outbox测试室', 'B-201', 10, 'ENABLED')", RESOURCE_ID, CATEGORY_ID);
        jdbc.update("INSERT INTO resource_slot(slot_id, resource_id, slot_date, start_time, end_time, "
                        + "booking_capacity, reserved_count, version, status) "
                        + "VALUES (?, ?, ?, '08:00:00', '09:00:00', 1, 0, 0, 'AVAILABLE')",
                SLOT_ID, RESOURCE_ID, LocalDate.now().plusDays(1));
        jdbc.update("INSERT INTO `user`(user_id, username, password, role, status) "
                + "VALUES (?, 'outbox_waitlist_user', 'x', 'USER', 'ENABLED')", WAITLIST_USER_ID);
        jdbc.update("INSERT INTO `user`(user_id, username, password, role, status) "
                + "VALUES (?, 'outbox_notify_user', 'x', 'USER', 'ENABLED')", NOTIFY_USER_ID);
    }

    @AfterEach
    void tearDown() {
        // 恢复真实 Mapper 行为，避免失败用例的桩影响后续测试。
        reset(userNotificationMapper);
        jdbc.update("DELETE FROM user_notification");
        jdbc.update("DELETE FROM outbox_event");
        jdbc.update("DELETE FROM reservation WHERE slot_id = ?", SLOT_ID);
        jdbc.update("DELETE FROM waitlist WHERE slot_id = ?", SLOT_ID);
        jdbc.update("DELETE FROM resource_slot WHERE slot_id = ?", SLOT_ID);
        jdbc.update("DELETE FROM resource WHERE resource_id = ?", RESOURCE_ID);
        jdbc.update("DELETE FROM `user` WHERE user_id IN (?, ?)", WAITLIST_USER_ID, NOTIFY_USER_ID);
    }

    @Test
    @DisplayName("递补最后一步写 Outbox 失败：预约、容量、候补状态全部回滚，不产生半截通知")
    void promoteRollsBackEverythingWhenOutboxInsertFails() {
        jdbc.update("INSERT INTO waitlist(user_id, resource_id, slot_id, request_id, active_key, queue_no, status) "
                        + "VALUES (?, ?, ?, 'promote-rollback-wait', ?, 1, 'WAITING')",
                WAITLIST_USER_ID, RESOURCE_ID, SLOT_ID, WAITLIST_USER_ID + ":" + SLOT_ID);
        Long waitlistId = jdbc.queryForObject(
                "SELECT waitlist_id FROM waitlist WHERE user_id = ? AND slot_id = ?",
                Long.class, WAITLIST_USER_ID, SLOT_ID);

        // 预置同 event_key 的事件，让递补末尾 OutboxService.publish 的唯一键冲突。
        // 该失败发生在预约落库、容量扣减、候补状态更新之后，能验证整个事务是否原子回滚。
        insertEvent("WAITLIST_PROMOTED:" + waitlistId, "TEST_BLOCKER",
                "{\"userId\":" + WAITLIST_USER_ID + "}");

        assertThatThrownBy(() -> waitlistService.promoteNext(SLOT_ID))
                .isInstanceOf(DuplicateKeyException.class);

        assertEquals(0, jdbc.queryForObject(
                "SELECT COUNT(*) FROM reservation WHERE slot_id = ?", Integer.class, SLOT_ID),
                "递补失败后不能留下预约");
        assertEquals(0, jdbc.queryForObject(
                "SELECT reserved_count FROM resource_slot WHERE slot_id = ?", Integer.class, SLOT_ID),
                "递补失败后容量占用必须回滚");
        assertThat(jdbc.queryForObject(
                "SELECT status FROM waitlist WHERE waitlist_id = ?", String.class, waitlistId))
                .isEqualTo("WAITING");
        assertThat(jdbc.queryForObject(
                "SELECT active_key FROM waitlist WHERE waitlist_id = ?", String.class, waitlistId))
                .isEqualTo(WAITLIST_USER_ID + ":" + SLOT_ID);
        assertEquals(0, notificationCount(), "递补事务失败不能留下半截通知");
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM outbox_event", Integer.class),
                "只允许保留预置的阻塞事件，递补事件必须随事务回滚");
    }

    @Test
    @DisplayName("递补成功链路：Outbox 事件落库后经 relay 生成站内通知")
    void successfulPromotionRelaysToNotification() {
        jdbc.update("INSERT INTO waitlist(user_id, resource_id, slot_id, request_id, active_key, queue_no, status) "
                        + "VALUES (?, ?, ?, 'promote-success-wait', ?, 1, 'WAITING')",
                WAITLIST_USER_ID, RESOURCE_ID, SLOT_ID, WAITLIST_USER_ID + ":" + SLOT_ID);
        Long waitlistId = jdbc.queryForObject(
                "SELECT waitlist_id FROM waitlist WHERE user_id = ? AND slot_id = ?",
                Long.class, WAITLIST_USER_ID, SLOT_ID);

        assertThat(waitlistService.promoteNext(SLOT_ID)).isTrue();

        assertEquals(1, jdbc.queryForObject(
                "SELECT COUNT(*) FROM reservation WHERE slot_id = ? AND status = 'CONFIRMED'",
                Integer.class, SLOT_ID));
        assertEquals("PROMOTED", jdbc.queryForObject(
                "SELECT status FROM waitlist WHERE waitlist_id = ?", String.class, waitlistId));
        assertEquals("PENDING", eventStatus(jdbc.queryForObject(
                "SELECT event_id FROM outbox_event WHERE event_key = ?",
                Long.class, "WAITLIST_PROMOTED:" + waitlistId)));

        // OutboxService 用 Java 毫秒时间写 next_retry_at，可能比 MySQL NOW() 略晚；
        // 生产环境由 3s 调度兜底，测试里直接拉回一秒避免等待。
        jdbc.update("UPDATE outbox_event SET next_retry_at = DATE_SUB(NOW(3), INTERVAL 1 SECOND) "
                + "WHERE event_key = ?", "WAITLIST_PROMOTED:" + waitlistId);
        outboxRelayTask.relay();

        assertEquals(1, notificationCount());
        assertEquals(WAITLIST_USER_ID, jdbc.queryForObject(
                "SELECT user_id FROM user_notification WHERE event_key = ?",
                Long.class, "WAITLIST_PROMOTED:" + waitlistId));
        assertEquals("WAITLIST_PROMOTED", jdbc.queryForObject(
                "SELECT type FROM user_notification WHERE event_key = ?",
                String.class, "WAITLIST_PROMOTED:" + waitlistId));
        String content = jdbc.queryForObject(
                "SELECT content FROM user_notification WHERE event_key = ?",
                String.class, "WAITLIST_PROMOTED:" + waitlistId);
        assertThat(content)
                .isNotNull()
                .doesNotContain("null")
                .contains("08:00", "09:00");
        assertEquals("SENT", eventStatus(jdbc.queryForObject(
                "SELECT event_id FROM outbox_event WHERE event_key = ?",
                Long.class, "WAITLIST_PROMOTED:" + waitlistId)));
    }

    @Test
    @DisplayName("超时未签到过期链路：Outbox 快照包含研修室与时段信息，通知文案不含 null")
    void expiredReservationRelaysSnapshotToNotification() {
        LocalDate slotDate = LocalDate.now().minusDays(1);
        jdbc.update("UPDATE resource_slot SET slot_date = ?, reserved_count = 1, status = 'FULL' WHERE slot_id = ?",
                slotDate, SLOT_ID);
        jdbc.update("INSERT INTO reservation(user_id, slot_id, request_id, active_key, status) "
                        + "VALUES (?, ?, 'expire-snapshot-req', ?, 'CONFIRMED')",
                WAITLIST_USER_ID, SLOT_ID, String.valueOf(SLOT_ID));
        Long reservationId = jdbc.queryForObject(
                "SELECT reservation_id FROM reservation WHERE user_id = ? AND slot_id = ?",
                Long.class, WAITLIST_USER_ID, SLOT_ID);

        assertEquals(1, reservationService.expireUnCheckedInReservations());

        String eventKey = "RESERVATION_EXPIRED:" + reservationId;
        jdbc.update("UPDATE outbox_event SET next_retry_at = DATE_SUB(NOW(3), INTERVAL 1 SECOND) "
                + "WHERE event_key = ?", eventKey);
        outboxRelayTask.relay();

        assertEquals(1, notificationCount());
        assertEquals("RESERVATION_EXPIRED", jdbc.queryForObject(
                "SELECT type FROM user_notification WHERE event_key = ?", String.class, eventKey));
        String content = jdbc.queryForObject(
                "SELECT content FROM user_notification WHERE event_key = ?", String.class, eventKey);
        assertThat(content)
                .isNotNull()
                .doesNotContain("null")
                .contains("Outbox测试室", slotDate.toString(), "08:00", "09:00");
        assertEquals("SENT", eventStatus(jdbc.queryForObject(
                "SELECT event_id FROM outbox_event WHERE event_key = ?", Long.class, eventKey)));
    }

    @Test
    @DisplayName("同一 PENDING 事件被重复消费：站内通知只生成 1 条")
    void reprocessingSamePendingEventProducesSingleNotification() {
        OutboxEvent event = insertEvent("IT:IDEMPOTENT:1", "WAITLIST_PROMOTED", promotionPayload());

        outboxRelayTask.relay();
        assertEquals("SENT", eventStatus(event.getEventId()));
        assertEquals(1, notificationCount());

        // 模拟消息表状态被重复置回 PENDING（例如上一次 markSent 丢失后重扫）。
        jdbc.update("UPDATE outbox_event SET status = 'PENDING', next_retry_at = DATE_SUB(NOW(3), INTERVAL 1 SECOND) "
                + "WHERE event_id = ?", event.getEventId());
        outboxRelayTask.relay();

        assertEquals(1, notificationCount(), "同一 event_key 的通知必须保持幂等");
        assertEquals("SENT", eventStatus(event.getEventId()));
    }

    @Test
    @DisplayName("通知写入失败：事件进入重试，达到上限后进入 DEAD，状态可查询且无通知")
    void notificationFailureRetriesThenMovesToDeadLetter() {
        doThrow(new RuntimeException("simulated notification insert failure"))
                .when(userNotificationMapper).insert(any(UserNotification.class));
        OutboxEvent event = insertEvent("IT:FAIL:1", "WAITLIST_PROMOTED", promotionPayload());

        // 每次都把下次重试时间拉回当前，避免测试等待 30s 的退避。
        for (int attempt = 1; attempt <= 5; attempt++) {
            jdbc.update("UPDATE outbox_event SET next_retry_at = DATE_SUB(NOW(3), INTERVAL 1 SECOND) "
                    + "WHERE event_id = ?", event.getEventId());
            outboxRelayTask.relay();
            if (attempt == 1) {
                assertThat(eventStatus(event.getEventId())).isEqualTo("PENDING");
                assertThat(jdbc.queryForObject(
                        "SELECT retry_count FROM outbox_event WHERE event_id = ?", Integer.class, event.getEventId()))
                        .isEqualTo(1);
            }
        }

        OutboxEvent persisted = outboxEventMapper.selectById(event.getEventId());
        assertThat(persisted.getStatus()).isEqualTo(OutboxEventStatus.DEAD);
        assertThat(persisted.getRetryCount()).isEqualTo(4);
        assertEquals(0, notificationCount(), "通知写入持续失败时不能产生通知数据");
    }

    private OutboxEvent insertEvent(String eventKey, String eventType, String payload) {
        LocalDateTime now = LocalDateTime.now();
        OutboxEvent event = OutboxEvent.builder()
                .eventKey(eventKey)
                .eventType(eventType)
                .payload(payload)
                .status(OutboxEventStatus.PENDING)
                .retryCount(0)
                .nextRetryAt(now.minusSeconds(1))
                .createdAt(now)
                .updatedAt(now)
                .build();
        outboxEventMapper.insert(event);
        return event;
    }

    private String promotionPayload() {
        return "{\"userId\":" + NOTIFY_USER_ID
                + ",\"resourceId\":\"B-201\""
                + ",\"slotDate\":\"2026-12-19\""
                + ",\"startTime\":\"08:00:00\""
                + ",\"endTime\":\"09:00:00\"}";
    }

    private String eventStatus(Long eventId) {
        return jdbc.queryForObject("SELECT status FROM outbox_event WHERE event_id = ?", String.class, eventId);
    }

    private int notificationCount() {
        return jdbc.queryForObject("SELECT COUNT(*) FROM user_notification", Integer.class);
    }
}
