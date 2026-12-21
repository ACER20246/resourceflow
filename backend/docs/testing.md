# ResourceFlow 测试与压测报告

本文统一记录项目的 **自动化测试运行方式**、**真实数据库并发验收证据**（`ReservationConcurrencyTest`）以及 **JMeter 压测结果与死锁复盘**。

---

## 一、核心结论

- **真实库并发单测（`ReservationConcurrencyTest`）**：`Tests run: 20, Failures: 0, Errors: 0, Skipped: 0`（`23.99s`），覆盖 30 人抢 1、取消+递补+抢约三方竞争、幂等重试、落库失败补偿与物理唯一键兜底。
- **场景 1A（瞬时抢约，30 并发屏障）**：开/关闸门均 **0 超卖、0 个 5xx**；开闸门后 Avg **↓92.2%**（1540.70ms → 119.87ms）、P50 **↓95.4%**、P95 **↓95.1%**（1625ms → 79ms）。
- **场景 1B（满员冲刷，30 并发 × 60s）**：开闸门后 QPS 从 **333.23 → 2,741.09（8.23×，+722.57%）**，Avg **↓88.10%**，P95 **↓87.41%**（135ms → 17ms），P99 **↓83.78%**（185ms → 30ms），0 个 5xx。
- **场景 2（“创建 → 取消”稳态闭环，50 并发 × 5min）**：创建 **497.80 TPS** + 取消 **497.78 TPS** ≈ **995.58 写 TPS**；停压后 `confirmed_cnt = 33 == reserved_sum = 33`（0 超卖、0 泄漏）；定位出 `2 / 141,598 (0.001%)` 的 `uk_reservations_active_key` 间隙锁死锁。
- **场景 3（Redis 故障注入）**：宕机态仍 **`200=1, 409=29, 5xx=0`**；恢复态 **`409=30, 5xx=0`**。
- **场景 4（候补递补 + Outbox 通知）**：20 并发取消 **20/20 成功**、`outbox_event` **20 条全 `SENT`（DEAD=0）**、`user_notification` **20 条无 `"null"`**；异步审计有界队列峰值丢弃不反压主链路。

---

## 二、自动化测试命令与隔离策略

### 2.1 常用命令（在 `backend/` 目录执行）

```powershell
# 仅单元测试（不依赖 MySQL / Redis）
mvn "-Dtest=!ReservationConcurrencyTest,!LuaScriptSmokeTest,!PromotionOutboxIntegrationTest" test

# 并发验收（需要真实 resourceflow_test + Redis db 2，要求 MySQL 严格模式）
mvn -Dtest=ReservationConcurrencyTest test

# 仅跑“取消 + 递补 + 抢约”三方竞争（@RepeatedTest(3)）
mvn "-Dtest=ReservationConcurrencyTest#cancelPromotionAndNewBookingsCompete" test

# Redis Lua 冒烟 / Outbox 递补与过期集成测试
mvn -Dtest=LuaScriptSmokeTest test
mvn -Dtest=PromotionOutboxIntegrationTest test

# 全部测试
mvn test
```

### 2.2 `test` Profile 隔离（不污染开发库）

- `ReservationConcurrencyTest` 使用 `@ActiveProfiles({"dev", "test"})`，`test` 覆盖 `dev`：**MySQL `resourceflow_test`、Redis `db 2`、Hikari `maximum-pool-size=40`、建议 `scheduling.enabled=false`**。
- `@BeforeEach` 只清理 `resourceflow_test` 的业务表及 Redis `db 2` 中 `slot:*` / `reservation:idempotent:*` 前缀键（无 `FLUSHDB` / `FLUSHALL`）。
- 运行后实测对照：开发库 `resourceflow` 行数（8 用户 / 20 预约 / 364 时段）与 Redis `db 0`（9 键）均保持不变。

> **注意**：清理 SQL 不带库名保护，切勿用 `--spring.profiles.active=dev` 强行覆盖测试 profile。

---

## 三、并发集成测试明细（`ReservationConcurrencyTest`）

执行时间：2026-12-18｜环境：Windows 11、JDK 21.0.9、Maven 3.9.9、Spring Boot 4.1.1、MySQL 8.0.43（`STRICT_TRANS_TABLES`）、Redis 8.10.1｜结果：`Tests run: 20, Failures: 0, Errors: 0, Skipped: 0`（23.99s）。

| # | 场景 / 测试方法 | 次数 | 并发规模 | 结果与库终态 |
|---:|---|---:|---|---|
| 1 | 闸门开抢约 `onlyOneSucceedsWithGateOn` | 1 | 30 抢 1 | 成功 1，失败 29；`reserved_count=1`，`FULL`，锁已释放 |
| 2 | 闸门关抢约 `onlyOneSucceedsWithGateOff` | 1 | 30 抢 1 | 成功 1，失败 29；`reserved_count=1`，`FULL`，无 Redis 键 |
| 3 | 取消+递补+抢约 `cancelPromotionAndNewBookingsCompete` | 3 | 10 并发（1 取消+1 递补+8 抢约） | 取消 1、递补 1、重复递补 0、新抢约 0；原预约 `CANCELLED`，候补 `PROMOTED` 且 `active_key=NULL` |
| 4 | 同用户重叠时段 `sameUserConcurrentOverlappingSlotsOnlyOneSucceeds` | 1 | 2 并发重叠时段 | 成功 1，`RESERVATION_OVERLAP` 拒绝 1 |
| 5 | 闸门开 + 同 `requestId` `sameRequestIdProducesSingleReservation` | 1 | 10 并发 | 1 个写库成功，其余按处理中拒绝；仅 1 行预约 |
| 6 | 闸门关 + 同 `requestId` `sameRequestIdProducesSingleReservationWithGateOff` | 1 | 10 并发 | 10 个成功响应指向同一 `reservationId`；仅 1 行 |
| 7 | 落库失败补偿 `releaseSlotWhenInsertFails` | 1 | 超长备注失败后重试 | 首次回补并清理 Redis 占位；重试成功 1 |
| 8 | 时段开始后幂等重试 `idempotentRetrySucceedsAfterSlotStarts` | 1 | 同 `requestId` 重试 | 均返回同一预约，未新增行 |
| 9 | 候补取消后幂等重试 `waitlistRetryReturnsCancelledRecord` | 1 | 入队→取消→重试 | 返回原 `CANCELLED` 候补，无重复行 |
| 10 | 未签到过期 `expireNoShowClosesSlotAndClearsActiveKey` | 1 | 1 条已开始未签到 | 预约与时段均为 `EXPIRED`，`active_key=NULL`，`reserved_count=0` |
| 11 | 物理唯一键 `activeKeyPhysicallyBlocksSecondConfirmedReservation` | 1 | 2 次直插同 `slot_id` | 第 2 条 `DuplicateKeyException` 拦截 |
| 12 | 未结束不完成 `checkedInReservationIsNotCompletedBeforeSlotEnd` | 1 | 1 条已签到未结束 | 仍 `CONFIRMED`，`active_key` 保留 |
| 13 | 结束后完成 `checkedInReservationCompletesAfterSlotEnd` | 1 | 1 条已签到已结束 | `COMPLETED`，`active_key=NULL`，`reserved_count=1`（不回补） |
| 14 | 连续 5 轮抢约 `stableAcrossRounds` | 5 | 每轮 30 抢 1 | 每轮均恰好 1 成功、`reserved_count=1` |

---

## 四、JMeter 压测结果（`test1` ~ `test5`）

执行时间：2026-12-20｜运行方式：`java -jar` + `--spring.profiles.active=test`（`resourceflow_test` + Redis `db 2`）｜HikariCP：`maximum-pool-size=20`、`connection-timeout=3000ms`（对齐 `application-prod.yml`）｜`full-ttl-seconds=300`、`redis.timeout=500ms`｜统计方式：全量 `.jtl` 精确排序计算 P50 / P95 / P99（不使用 HTML 报告 2 万滑动窗口估算）；场景 2 剔除前 15s ramp-up。

> **原始数据与核验**：为避免仓库体积膨胀，原始 `.jtl`（未压缩约 100 MB）已从工作区移除，仅保留可复现的 `.jmx`（已改为相对路径）、`scripts/*.py` 与 `analyze_jtl.py`。原始 `.jtl` 归档包如下（上传 GitHub Release 后替换下方占位链接即可）：
> - 归档文件：`jmeter-jtl-2026-12-20.zip`（`6.7 MB`，含 `test1`~`test5` 全部 9 份 `.jtl`，不含任何 JWT `tokens_*.csv`）
> - SHA256：`B6DCF35DA3C9884B268368D634E6D984CCD3CC9EF55E7DA7542F03D3BA22EABD`
> - Release 链接：`<待上传 GitHub Release 后填入>`
> - 复核方式：解压至 `backend/src/test/jmeter/` 后运行 `python analyze_jtl.py <jtl路径>` 即可核对下表统计指标。

| 场景 | 文件 | 组别 | 样本数 / 有效时长 | QPS / TPS | Avg | P50 | P95 | P99 | Max | 状态码与错误 |
|---|---|---|---:|---:|---:|---:|---:|---:|---:|---|
| **1A** 瞬时抢约（30 并发屏障） | `test1/s1a_off.jtl` | 关闸门 | 30 / 1.64s | 18.34 | 1540.70ms | 1519ms | 1625ms | 1636ms | 1636ms | `200=1, 409=29, 5xx=0` |
| **1A** 瞬时抢约（30 并发屏障） | `test1/s1a_on.jtl` | **开闸门** | 30 / 1.50s | 20.07 | **119.87ms** | **70ms** | **79ms** | 1495ms | 1495ms | `200=1, 409=29, 5xx=0` |
| **1B** 满员冲刷（30 并发 60s） | `test2/s1b_off.jtl` | 关闸门 | 19,991 / 59.99s | 333.23 | 88.58ms | 81ms | 135ms | 185ms | 874ms | `409=19,991, 5xx=0` |
| **1B** 满员冲刷（30 并发 60s） | `test2/s1b_on.jtl` | **开闸门** | 164,101 / 59.87s | **2,741.09** | **10.54ms** | **9ms** | **17ms** | **30ms** | 2055ms | `409=164,101, 5xx=0` |
| **2** 稳态闭环（50 并发 5min） | `test3/s2_on.jtl` | 创建预约 | 141,598 / 284.45s | **497.80** | 52.87ms | 40ms | 149ms | 256ms | 1746ms | `200=141,596, 500=2 (0.001%)` |
| **2** 稳态闭环（50 并发 5min） | `test3/s2_on.jtl` | 取消预约 | 141,593 / 284.45s | **497.78** | 47.00ms | 34ms | 154ms | 253ms | 1880ms | `200=141,593, err=0 (0.000%)` |
| **3** Redis 故障注入（30 并发） | `test4/s3_down.jtl` | 宕机态 | 30 / 1.60s | 18.77 | 1171.53ms | 1162ms | 1225ms | 1598ms | 1598ms | `200=1, 409=29, 5xx=0` |
| **3** Redis 故障注入（30 并发） | `test4/s3_recovered.jtl` | 恢复态 | 30 / 1.21s | 24.83 | 1130.37ms | 1139ms | 1200ms | 1207ms | 1207ms | `200=0, 409=30, 5xx=0` |
| **4** 并发取消递补（20 并发） | `test5/s4.jtl` | 并发取消 | 20 / 0.13s | 151.52 | 109.50ms | 105ms | 126ms | 132ms | 132ms | `200=20, err=0 (0.000%), 5xx=0` |

> **口径说明**：1A/1B/3 中的业务拒绝 `HTTP 409` 在 JMeter 默认统计里会被标为 `success=false`，实际全部 **0 个 5xx、0 个网络错误**；1A 开闸门 29 笔全部为 `RESERVATION_3008`（Redis 抢占锁快速拦截），`P99=1495ms` 为唯一抢到锁落库的 1 笔。

### 4.1 关键排障与根因复盘

1. **场景 1B 首轮端口耗尽作废**：首轮因 `same_user_on_next_iteration=false` 导致每轮新建 TCP 连接，两组均在 ~16,160 次请求后打满 Windows 临时端口池（`java.net.BindException`），且空 `JSR223 断言` 导致日志膨胀至 45.6 MB。改为 `true`（复用 30 条 Keep-Alive 长连接）并清理空断言后重跑得到上表干净数据。
2. **场景 2 数据一致性与异步审计隔离**：
   - `confirmed_cnt = 33 == reserved_sum = 33`（停压瞬间在途未取消的 33 笔），0 超卖、0 名额泄漏。
   - `operation_log` 累计落库 `CREATE SUCCESS = 130,316`、`CANCEL SUCCESS = 121,220`、`CREATE FAILURE = 62,118`（含此前 1A/1B/3 累计的 409），差额由 `auditExecutor`（核心 2、最大 4、队列 100）在峰值按拒绝策略告警丢弃，**未反压主链路**。
3. **场景 2 两笔 `HTTP 500` 的 InnoDB 死锁定位**（`SHOW ENGINE INNODB STATUS`）：
   - 两个不同用户、不同时段的 `INSERT`（`active_key='99119'` 与 `'99120'`）同时落在 `uk_reservations_active_key` 上 `'99121'` 之前的同一个间隙（刚取消后两个键均置 `NULL`，间隙合并）。
   - `ReservationTxService.create()` 默认沿用 `REPEATABLE READ`：两事务均先持有 `'99121'` 前的 `S gap lock`，再同时等待 `X insert intention gap lock` → 死锁回滚抛出未捕获的 `DeadlockLoserDataAccessException` → 转为 `500 COMMON_0009`（`2 / 141,598 = 0.001%`）。
   - **优化方向**：将 `create()` 隔离级别改为与 `cancelReservation` 一致的 `READ_COMMITTED`，并对死锁异常增加有限重试或明确错误码映射。
4. **场景 4 端到端验证**：`s4.jtl` 20/20 `200 OK`、`outbox_event` 20 条全 `SENT`（无 `PENDING`/`DEAD`）、`user_notification` 20 条且 `has_null=0`；按 `WaitlistServiceImpl.promoteNext` 同事务原子性，20 条 `SENT` 均在 `createFromWaitlist` 与 `markPromoted` 成功后写入。

### 4.2 JMeter 踩坑备忘

- **JMeter 必须用 JDK 21**（JDK 24 下 Groovy 断言报 `Unsupported class file major version 68`）。
- 循环压测线程组务必启用 `Same user on each iteration` 与 `Use KeepAlive`；多账号登录超过 30 个时临时传 `--resourceflow.rate-limit.enabled=false`。
- 场景 4 需显式传 `--resourceflow.scheduling.enabled=true` 让 `OutboxRelayTask`（每 3s）运行；清理 Redis 时务必带 `-n 2`（避免误删开发库 `db 0`）。

---

## 五、数据边界

1. **未单独采集场景 1B 的 MySQL `SHOW GLOBAL STATUS` 差值**：报告不虚构 `Com_select` / `Com_update` / `Innodb_row_lock_waits` 削减百分比；仅按代码路径说明——命中 `slot:full` 直接在 Redis 层返回 `409`，不进入预约写事务。
2. **场景 4 未保留取消后的 `reservation` / `waitlist` 截图快照**：通过 `s4.jtl` + `outbox_event` + `user_notification` 及同事务约束交叉印证（此前误截于取消前的快照不纳入证据）。
3. **场景 3 恢复态单轮样本延迟仍 1130.37ms**：因宕机期间未写 `slot:full`，恢复后首轮 30 线程同时穿透至 DB（首笔补写）；未追加第 3 轮验证热拦截延迟回落。
4. **单机同机压测口径**：JMeter、后端、MySQL、Redis 同机共享资源，绝对 TPS 受硬件调度影响，同机对照结论可复现。
5. **死锁目前为基线记录与根因定位**：本文记录 `REPEATABLE READ` 下的真实表现（`0.001%`），切换 `READ_COMMITTED` 后可另行复测。
