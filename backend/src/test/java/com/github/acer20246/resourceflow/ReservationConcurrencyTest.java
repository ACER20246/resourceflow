package com.github.acer20246.resourceflow;

import com.github.acer20246.resourceflow.common.enums.ErrorCode;
import com.github.acer20246.resourceflow.common.enums.ReservationStatus;
import com.github.acer20246.resourceflow.common.exception.BusinessException;
import com.github.acer20246.resourceflow.common.redis.ReservationKeys;
import com.github.acer20246.resourceflow.dto.ReservationDTO;
import com.github.acer20246.resourceflow.dto.WaitlistDTO;
import com.github.acer20246.resourceflow.service.ReservationGuard;
import com.github.acer20246.resourceflow.service.ReservationService;
import com.github.acer20246.resourceflow.service.WaitlistService;
import com.github.acer20246.resourceflow.vo.ReservationVO;
import com.github.acer20246.resourceflow.vo.WaitlistVO;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.IntFunction;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Day 12 验收：同一资源同一时段，并发下只能成功一次。
 *
 * <p>刻意不使用 @Transactional：多线程各自开连接，测试方法上的事务对它们不可见，
 * 断言会虚假通过。全程直连真实 MySQL（resourceflow_test）与真实 Redis（db 1）。</p>
 */
@SpringBootTest
@ActiveProfiles({"dev", "test"})
class ReservationConcurrencyTest {

    private static final int THREADS = 30;
    private static final long RESOURCE_ID = 9001L;
    private static final long SLOT_ID = 9001L;
    private static final long USER_ID_BASE = 9100L;
    private static final LocalDate SLOT_DATE = LocalDate.now().plusDays(1);

    @Autowired private ReservationService reservationService;
    @Autowired private WaitlistService waitlistService;
    @Autowired private ReservationGuard guard;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private StringRedisTemplate redis;

    @BeforeEach
    void setUp() {
        // 顺序无所谓（01-schema.sql 里没有外键），但从子到父删更安全
        jdbc.update("DELETE FROM reservation");
        jdbc.update("DELETE FROM waitlist");
        jdbc.update("DELETE FROM resource_slot");
        jdbc.update("DELETE FROM resource");
        jdbc.update("DELETE FROM `user`");

        // 预约会校验分类与研修室均为 ENABLED；测试夹具不能依赖外部 seed 是否执行过。
        jdbc.update("INSERT INTO category(category_id, name, status) VALUES (1, '并发测试分类', 'ENABLED') "
                + "ON DUPLICATE KEY UPDATE name = '并发测试分类', status = 'ENABLED'");
        jdbc.update("INSERT INTO resource(resource_id, category_id, name, location, capacity, status) "
                + "VALUES (?, 1, ?, 'A-101', 10, 'ENABLED')", RESOURCE_ID, "并发测试室");

        jdbc.update("INSERT INTO resource_slot(slot_id, resource_id, slot_date, start_time, end_time, "
                        + "booking_capacity, reserved_count, version, status) "
                        + "VALUES (?, ?, ?, '09:00:00', '10:00:00', 1, 0, 0, 'AVAILABLE')",
                SLOT_ID, RESOURCE_ID, SLOT_DATE);

        for (int i = 0; i < THREADS; i++) {
            jdbc.update("INSERT INTO `user`(user_id, username, password, role, status) "
                    + "VALUES (?, ?, 'x', 'USER', 'ENABLED')", USER_ID_BASE + i, "concurrent_u" + i);
        }

        // 严格模式是「用超长 remark 制造 insert 失败」这个用例的前提
        String sqlMode = jdbc.queryForObject("SELECT @@SESSION.sql_mode", String.class);
        assertTrue(sqlMode != null && sqlMode.toUpperCase().contains("STRICT"),
                "MySQL 未开启严格模式，超长 remark 会被静默截断，补偿用例将失去意义: " + sqlMode);

        clearTestRedis();
    }

    @AfterEach
    void tearDown() {
        ReflectionTestUtils.setField(guard, "enabled", true);
    }

    // ── 用例 ─────────────────────────────────────────────────────

    @Test
    @DisplayName("闸门开启：30 人抢 1 个名额，恰好成功 1 个")
    void onlyOneSucceedsWithGateOn() throws Exception {
        int success = runConcurrently(THREADS, i -> new Attempt(USER_ID_BASE + i, dto("req-" + i)));

        assertExactlyOne(success);
        assertTrue(Boolean.TRUE.equals(redis.hasKey(fullKey())), "成功后应写入短期已满标记");
        assertFalse(Boolean.TRUE.equals(redis.hasKey(slotKey())), "短期抢占锁必须在 finally 中释放");
    }

    @Test
    @DisplayName("闸门关闭：压力全打到数据库，仍然恰好成功 1 个")
    void onlyOneSucceedsWithGateOff() throws Exception {
        ReflectionTestUtils.setField(guard, "enabled", false);

        int success = runConcurrently(THREADS, i -> new Attempt(USER_ID_BASE + i, dto("req-" + i)));

        assertExactlyOne(success);
        assertFalse(Boolean.TRUE.equals(redis.hasKey(slotKey())), "降级时不应写抢占锁");
        assertFalse(Boolean.TRUE.equals(redis.hasKey(fullKey())), "降级时不应写已满标记");
    }

    @RepeatedTest(3)
    @DisplayName("取消释放名额：候补递补、重复递补与并发抢约同时发生，最终只有 1 笔有效预约")
    void cancelPromotionAndNewBookingsCompete() throws Exception {
        long holderUserId = USER_ID_BASE;
        long waitlistUserId = USER_ID_BASE + 1;
        int bookerCount = 8;

        // 夹具：A 持有唯一名额，时段已满；B 已在该时段排队。
        jdbc.update("UPDATE resource_slot SET reserved_count = 1, status = 'FULL' WHERE slot_id = ?", SLOT_ID);
        jdbc.update("INSERT INTO reservation(user_id, slot_id, request_id, active_key, status, created_at, updated_at) "
                        + "VALUES (?, ?, 'cancel-race-holder', ?, 'CONFIRMED', NOW(3), NOW(3))",
                holderUserId, SLOT_ID, String.valueOf(SLOT_ID));
        Long reservationId = jdbc.queryForObject(
                "SELECT reservation_id FROM reservation WHERE user_id = ? AND slot_id = ?",
                Long.class, holderUserId, SLOT_ID);
        WaitlistVO waiting = waitlistService.joinWaitlist(
                new WaitlistDTO(SLOT_ID, "cancel-race-wait"), waitlistUserId);

        int participants = bookerCount + 2;
        CountDownLatch ready = new CountDownLatch(participants);
        CountDownLatch start = new CountDownLatch(1);
        AtomicReference<Throwable> unexpected = new AtomicReference<>();
        ExecutorService pool = Executors.newFixedThreadPool(participants);
        List<Future<Boolean>> bookingFutures = new ArrayList<>(bookerCount);

        try {
            Future<ReservationVO> cancelFuture = pool.submit(() -> {
                ready.countDown();
                start.await();
                return reservationService.cancelReservation(reservationId, holderUserId, false);
            });
            Future<Boolean> extraPromotionFuture = pool.submit(() -> {
                ready.countDown();
                start.await();
                return waitlistService.promoteNext(SLOT_ID);
            });

            for (int i = 0; i < bookerCount; i++) {
                long bookerUserId = USER_ID_BASE + 2 + i;
                String requestId = "cancel-race-book-" + i;
                bookingFutures.add(pool.submit(() -> {
                    ready.countDown();
                    start.await();
                    try {
                        reservationService.createReservation(bookerUserId, dto(requestId));
                        return true;
                    } catch (BusinessException e) {
                        return false;
                    } catch (Throwable t) {
                        unexpected.compareAndSet(null, t);
                        return false;
                    }
                }));
            }

            assertTrue(ready.await(10, TimeUnit.SECONDS), "并发线程未能全部就位");
            start.countDown();

            ReservationVO cancelled = cancelFuture.get(60, TimeUnit.SECONDS);
            Boolean extraPromoted = extraPromotionFuture.get(60, TimeUnit.SECONDS);
            int bookingSuccess = 0;
            for (Future<Boolean> future : bookingFutures) {
                if (Boolean.TRUE.equals(future.get(60, TimeUnit.SECONDS))) {
                    bookingSuccess++;
                }
            }

            if (unexpected.get() != null) {
                throw new AssertionError("取消与递补竞争中出现非业务异常", unexpected.get());
            }

            assertEquals(ReservationStatus.CANCELLED, cancelled.getStatus(), "原预约应取消成功");

            // 取消事务内应完成 B 的递补；另一个显式递补线程只能看到队列已被消费。
            assertFalse(Boolean.TRUE.equals(extraPromoted), "同一候补不应被重复递补");
            assertEquals(0, bookingSuccess, "名额已被候补递补，新抢约请求不应成功");
            assertEquals(1, countActiveReservations(), "最终只允许 1 笔 CONFIRMED 预约");
            assertEquals(1, countReserved(), "名额只允许占用一次");

            Long winnerUserId = jdbc.queryForObject(
                    "SELECT user_id FROM reservation WHERE slot_id = ? AND status = 'CONFIRMED'",
                    Long.class, SLOT_ID);
            assertEquals(waitlistUserId, winnerUserId, "释放出的名额应递补给队首候补用户");
            assertEquals("WAITLIST:" + waiting.getWaitlistId(), jdbc.queryForObject(
                    "SELECT request_id FROM reservation WHERE slot_id = ? AND status = 'CONFIRMED'",
                    String.class, SLOT_ID));
            assertEquals("PROMOTED", jdbc.queryForObject(
                    "SELECT status FROM waitlist WHERE waitlist_id = ?", String.class, waiting.getWaitlistId()));
            assertNull(jdbc.queryForObject(
                    "SELECT active_key FROM waitlist WHERE waitlist_id = ?", String.class, waiting.getWaitlistId()),
                    "递补后必须清空候补活跃键，允许用户后续重新排队");
            assertEquals("FULL", jdbc.queryForObject(
                    "SELECT status FROM resource_slot WHERE slot_id = ?", String.class, SLOT_ID));
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    @DisplayName("同一用户不同 requestId 并发预约重叠时段：仅 1 笔成功，另一笔按时间冲突拒绝")
    void sameUserConcurrentOverlappingSlotsOnlyOneSucceeds() throws Exception {
        long userId = USER_ID_BASE;
        long secondSlotId = SLOT_ID + 1;
        // 两个时段属于同一研修室且时间重叠 [09:00,10:00) 与 [09:30,10:30)。
        // 同一用户并发请求会先锁时段行、再锁用户行，重叠校验在用户锁之后执行，因此必须串行化。
        jdbc.update("INSERT INTO resource_slot(slot_id, resource_id, slot_date, start_time, end_time, "
                        + "booking_capacity, reserved_count, version, status) "
                        + "VALUES (?, ?, ?, '09:30:00', '10:30:00', 1, 0, 0, 'AVAILABLE')",
                secondSlotId, RESOURCE_ID, SLOT_DATE);

        List<ReservationDTO> requests = List.of(
                dto(SLOT_ID, "same-user-overlap-a"),
                dto(secondSlotId, "same-user-overlap-b"));
        CountDownLatch ready = new CountDownLatch(requests.size());
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(requests.size());
        List<Future<BusinessException>> futures = new ArrayList<>(requests.size());

        try {
            for (ReservationDTO request : requests) {
                futures.add(pool.submit(() -> {
                    ready.countDown();
                    start.await();
                    try {
                        reservationService.createReservation(userId, request);
                        return null;
                    } catch (BusinessException e) {
                        return e;
                    }
                }));
            }
            assertTrue(ready.await(10, TimeUnit.SECONDS), "并发线程未能全部就位");
            start.countDown();

            int success = 0;
            List<BusinessException> rejected = new ArrayList<>();
            for (Future<BusinessException> future : futures) {
                BusinessException failure = future.get(60, TimeUnit.SECONDS);
                if (failure == null) {
                    success++;
                } else {
                    rejected.add(failure);
                }
            }

            assertEquals(1, success, "同一用户重叠时段只允许成功 1 笔");
            assertEquals(1, rejected.size(), "另一笔必须被业务规则拒绝");
            assertEquals(ErrorCode.RESERVATION_OVERLAP, rejected.getFirst().getCode(),
                    "第二笔应在用户行锁之后被时间重叠校验拦截");
            assertEquals(1, jdbc.queryForObject(
                    "SELECT COUNT(*) FROM reservation WHERE user_id = ? AND status = 'CONFIRMED'",
                    Integer.class, userId), "数据库中该用户只能有 1 笔有效预约");
            assertEquals(1, jdbc.queryForObject(
                    "SELECT SUM(reserved_count) FROM resource_slot WHERE slot_id IN (?, ?)",
                    Integer.class, SLOT_ID, secondSlotId), "两个重叠时段合计只能占用 1 个名额");
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    @DisplayName("同一 requestId 并发 10 次：只落 1 行，且返回同一个 reservationId")
    void sameRequestIdProducesSingleReservation() throws Exception {
        List<Attempt> attempts = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            attempts.add(new Attempt(USER_ID_BASE, dto("same-req")));
        }

        List<ReservationVO> succeeded = runAndCollect(attempts);

        assertEquals(1, countActiveReservations(), "同一 requestId 只能产生 1 行");
        assertFalse(succeeded.isEmpty(), "至少应有一个线程拿到结果");
        Long first = succeeded.get(0).getReservationId();
        assertNotNull(first);
        for (ReservationVO vo : succeeded) {
            assertEquals(first, vo.getReservationId(), "幂等命中必须返回同一个预约");
        }
    }

    @Test
    @DisplayName("闸门关闭 + 同一 requestId 并发 10 次：完全靠数据库唯一键兜底")
    void sameRequestIdProducesSingleReservationWithGateOff() throws Exception {
        ReflectionTestUtils.setField(guard, "enabled", false);

        List<Attempt> attempts = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            attempts.add(new Attempt(USER_ID_BASE, dto("same-req-off")));
        }

        List<ReservationVO> succeeded = runAndCollect(attempts);

        assertEquals(1, countActiveReservations(), "同一 requestId 只能产生 1 行");
        assertEquals(1, countReserved(), "名额只允许被扣一次");
        assertEquals(10, succeeded.size(), "降级时后到请求应命中 DB 幂等查询，而不是报错");
        assertEquals(1, succeeded.stream().map(ReservationVO::getReservationId).distinct().count(),
                "所有成功响应必须指向同一笔预约");
        assertFalse(Boolean.TRUE.equals(redis.hasKey(slotKey())), "降级时不应写 Redis");
    }

    @Test
    @DisplayName("落库失败：Redis 占位被补偿释放，同一 requestId 可以重试")
    void releaseSlotWhenInsertFails() {
        long userId = USER_ID_BASE;

        ReservationDTO bad = dto("fail-req");
        bad.setRemark("x".repeat(600));   // remark 是 varchar(500)，insert 必然失败

        RuntimeException ex = assertThrows(RuntimeException.class,
                () -> reservationService.createReservation(userId, bad));
        assertFalse(ex instanceof BusinessException,
                "期望数据库写入失败，实际是业务校验先挂了: " + ex.getMessage());

        // 事务回滚：DB 名额还回去了
        assertEquals(0, countReserved(), "事务回滚后 reserved_count 必须归零");
        // 补偿释放：Redis 占位被删掉，而不是等 TTL
        assertFalse(Boolean.TRUE.equals(redis.hasKey(slotKey())),
                "占位没有被释放，n 仍存在说明 catch 里调错了方法");
        assertFalse(Boolean.TRUE.equals(redis.hasKey(idemKey(userId, "fail-req"))),
                "幂等键没清，用户会被自己上一次的失败挡住");

        // 同一个 requestId 现在应该能正常约上
        ReservationVO vo = reservationService.createReservation(userId, dto("fail-req"));
        assertNotNull(vo.getReservationId());
        assertEquals(1, countActiveReservations());
    }

    @Test
    @DisplayName("幂等重试：首次成功后时段开始，仍返回原预约")
    void idempotentRetrySucceedsAfterSlotStarts() {
        ReservationDTO request = dto("retry-after-start");
        ReservationVO first = reservationService.createReservation(USER_ID_BASE, request);
        jdbc.update("UPDATE resource_slot SET slot_date = ?, status = 'EXPIRED' WHERE slot_id = ?",
                LocalDate.now().minusDays(1), SLOT_ID);

        ReservationVO retry = reservationService.createReservation(USER_ID_BASE, request);

        assertEquals(first.getReservationId(), retry.getReservationId());
        assertEquals(1, countActiveReservations());
    }

    @Test
    @DisplayName("候补幂等：取消后使用原 requestId 重试仍返回原候补")
    void waitlistRetryReturnsCancelledRecord() {
        jdbc.update("UPDATE resource_slot SET reserved_count = 1, status = 'FULL' WHERE slot_id = ?", SLOT_ID);
        WaitlistDTO request = new WaitlistDTO(SLOT_ID, "waitlist-retry-1");
        WaitlistVO first = waitlistService.joinWaitlist(request, USER_ID_BASE);
        waitlistService.cancelWaitlist(first.getWaitlistId(), USER_ID_BASE);

        WaitlistVO retry = waitlistService.joinWaitlist(request, USER_ID_BASE);

        assertEquals(first.getWaitlistId(), retry.getWaitlistId());
        assertEquals("CANCELLED", retry.getStatus().name());
        Integer rows = jdbc.queryForObject(
                "SELECT COUNT(*) FROM waitlist WHERE user_id = ? AND request_id = ?",
                Integer.class, USER_ID_BASE, request.getRequestId());
        assertEquals(1, rows);
    }

    @Test
    @DisplayName("未签到过期：清空活跃键、回补计数并关闭时段")
    void expireNoShowClosesSlotAndClearsActiveKey() {
        jdbc.update("UPDATE resource_slot SET slot_date = ?, reserved_count = 1, status = 'FULL' WHERE slot_id = ?",
                LocalDate.now().minusDays(1), SLOT_ID);
        jdbc.update("INSERT INTO reservation(user_id, slot_id, request_id, active_key, status) "
                        + "VALUES (?, ?, ?, ?, 'CONFIRMED')",
                USER_ID_BASE, SLOT_ID, "expire-no-show", String.valueOf(SLOT_ID));

        assertEquals(1, reservationService.expireUnCheckedInReservations());

        assertEquals("EXPIRED", jdbc.queryForObject(
                "SELECT status FROM reservation WHERE slot_id = ?", String.class, SLOT_ID));
        assertNull(jdbc.queryForObject(
                "SELECT active_key FROM reservation WHERE slot_id = ?", String.class, SLOT_ID));
        assertEquals("EXPIRED", jdbc.queryForObject(
                "SELECT status FROM resource_slot WHERE slot_id = ?", String.class, SLOT_ID));
        assertEquals(0, countReserved());
    }

    @Test
    @DisplayName("物理唯一键：同一时段第二笔 CONFIRMED 预约直接落库失败")
    void activeKeyPhysicallyBlocksSecondConfirmedReservation() {
        jdbc.update("INSERT INTO reservation(user_id, slot_id, request_id, active_key, status) "
                        + "VALUES (?, ?, ?, ?, 'CONFIRMED')",
                USER_ID_BASE, SLOT_ID, "physical-lock-1", String.valueOf(SLOT_ID));

        assertThrows(DuplicateKeyException.class, () -> jdbc.update(
                "INSERT INTO reservation(user_id, slot_id, request_id, active_key, status) "
                        + "VALUES (?, ?, ?, ?, 'CONFIRMED')",
                USER_ID_BASE + 1, SLOT_ID, "physical-lock-2", String.valueOf(SLOT_ID)));
    }

    @Test
    @DisplayName("完成时间边界：已签到但时段未结束时仍保持 CONFIRMED")
    void checkedInReservationIsNotCompletedBeforeSlotEnd() {
        LocalDateTime now = LocalDateTime.now();
        jdbc.update("UPDATE resource_slot SET slot_date = ?, start_time = ?, end_time = ?, "
                        + "reserved_count = 1, status = 'FULL' WHERE slot_id = ?",
                now.toLocalDate(), now.minusMinutes(10).toLocalTime(),
                now.plusMinutes(50).toLocalTime(), SLOT_ID);
        jdbc.update("INSERT INTO reservation(user_id, slot_id, request_id, active_key, status, checked_in_at) "
                        + "VALUES (?, ?, ?, ?, 'CONFIRMED', ?)",
                USER_ID_BASE, SLOT_ID, "not-finished-before-end", String.valueOf(SLOT_ID), now.minusMinutes(5));

        assertEquals(0, reservationService.completeFinishedReservations());
        assertEquals("CONFIRMED", jdbc.queryForObject(
                "SELECT status FROM reservation WHERE slot_id = ?", String.class, SLOT_ID));
        assertEquals(String.valueOf(SLOT_ID), jdbc.queryForObject(
                "SELECT active_key FROM reservation WHERE slot_id = ?", String.class, SLOT_ID));
    }

    @Test
    @DisplayName("完成时间边界：已签到且时段已结束后置为 COMPLETED，不回补名额")
    void checkedInReservationCompletesAfterSlotEnd() {
        jdbc.update("UPDATE resource_slot SET slot_date = ?, reserved_count = 1, status = 'FULL' WHERE slot_id = ?",
                LocalDate.now().minusDays(1), SLOT_ID);
        jdbc.update("INSERT INTO reservation(user_id, slot_id, request_id, active_key, status, checked_in_at) "
                        + "VALUES (?, ?, ?, ?, 'CONFIRMED', ?)",
                USER_ID_BASE, SLOT_ID, "finished-after-end", String.valueOf(SLOT_ID), LocalDateTime.now().minusDays(1));

        assertEquals(1, reservationService.completeFinishedReservations());
        assertEquals("COMPLETED", jdbc.queryForObject(
                "SELECT status FROM reservation WHERE slot_id = ?", String.class, SLOT_ID));
        assertNull(jdbc.queryForObject(
                "SELECT active_key FROM reservation WHERE slot_id = ?", String.class, SLOT_ID));
        assertEquals(1, countReserved(), "完成使用不释放历史占用计数");
    }

    @RepeatedTest(5)
    @DisplayName("闸门开启连跑 5 轮：每轮都只成功 1 个（换成 50 轮就是压力测试）")
    void stableAcrossRounds() throws Exception {
        int success = runConcurrently(THREADS, i -> new Attempt(USER_ID_BASE + i, dto("round-" + i)));
        assertExactlyOne(success);
    }

    // ── 断言 ─────────────────────────────────────────────────────

    private void assertExactlyOne(int success) {
        assertEquals(1, success, "只允许一个请求成功");
        assertEquals(1, countReserved(), "reserved_count 必须等于成功数");
        assertEquals(1, countActiveReservations(), "活跃预约行数必须等于成功数");
    }

    private int countReserved() {
        return jdbc.queryForObject(
                "SELECT reserved_count FROM resource_slot WHERE slot_id = ?", Integer.class, SLOT_ID);
    }

    private int countActiveReservations() {
        return jdbc.queryForObject(
                "SELECT COUNT(*) FROM reservation WHERE slot_id = ? AND status = 'CONFIRMED'",
                Integer.class, SLOT_ID);
    }

    // ── 并发工具 ─────────────────────────────────────────────────

    private record Attempt(long userId, ReservationDTO dto) {
    }

    /** 就位即等，start 一次性放行；业务失败计 0，非业务异常直接抛出来。 */
    private int runConcurrently(int n, IntFunction<Attempt> factory) throws Exception {
        List<Future<Boolean>> futures = new ArrayList<>(n);
        AtomicReference<Throwable> unexpected = new AtomicReference<>();
        CountDownLatch ready = new CountDownLatch(n);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(n);

        try {
            for (int i = 0; i < n; i++) {
                Attempt attempt = factory.apply(i);
                futures.add(pool.submit(() -> {
                    ready.countDown();
                    start.await();
                    try {
                        reservationService.createReservation(attempt.userId(), attempt.dto());
                        return true;
                    } catch (BusinessException e) {
                        return false;
                    } catch (Throwable t) {
                        unexpected.compareAndSet(null, t);
                        return false;
                    }
                }));
            }
            assertTrue(ready.await(10, TimeUnit.SECONDS), "线程未能全部就位");
            start.countDown();

            int success = 0;
            for (Future<Boolean> f : futures) {
                if (Boolean.TRUE.equals(f.get(60, TimeUnit.SECONDS))) {
                    success++;
                }
            }
            if (unexpected.get() != null) {
                throw new AssertionError("出现非业务异常", unexpected.get());
            }
            return success;
        } finally {
            pool.shutdownNow();
        }
    }

    /** 收集成功返回的 VO；BusinessException（已满 / 处理中）视为合法失败。 */
    private List<ReservationVO> runAndCollect(List<Attempt> attempts) throws Exception {
        int n = attempts.size();
        List<Future<ReservationVO>> futures = new ArrayList<>(n);
        CountDownLatch ready = new CountDownLatch(n);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(n);

        try {
            for (Attempt attempt : attempts) {
                futures.add(pool.submit(() -> {
                    ready.countDown();
                    start.await();
                    try {
                        return reservationService.createReservation(attempt.userId(), attempt.dto());
                    } catch (BusinessException e) {
                        return null;
                    }
                }));
            }
            assertTrue(ready.await(10, TimeUnit.SECONDS), "线程未能全部就位");
            start.countDown();

            List<ReservationVO> succeeded = new ArrayList<>();
            for (Future<ReservationVO> f : futures) {
                ReservationVO vo = f.get(60, TimeUnit.SECONDS);
                if (vo != null) {
                    succeeded.add(vo);
                }
            }
            return succeeded;
        } finally {
            pool.shutdownNow();
        }
    }

    // ── 环境 ─────────────────────────────────────────────────────

    private ReservationDTO dto(String requestId) {
        return dto(SLOT_ID, requestId);
    }

    private ReservationDTO dto(long slotId, String requestId) {
        return ReservationDTO.builder()
                .resourceId(RESOURCE_ID)
                .slotId(slotId)
                .requestId(requestId)
                .build();
    }

    private String slotKey() {
        return ReservationKeys.slotClaim(SLOT_ID);
    }

    private String fullKey() {
        return ReservationKeys.slotFull(SLOT_ID);
    }

    private String idemKey(long userId, String requestId) {
        return "reservation:idempotent:" + userId + ":" + requestId;
    }

    /** 只删测试用的两类 key，绝不 flushDb —— 万一 profile 没生效，也不会清掉开发数据。 */
    private void clearTestRedis() {
        deleteByPattern("slot:*");
        deleteByPattern("reservation:idempotent:*");
    }

    private void deleteByPattern(String pattern) {
        Set<String> keys = redis.keys(pattern);
        if (keys != null && !keys.isEmpty()) {
            redis.delete(keys);
        }
    }
}
