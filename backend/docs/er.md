# ResourceFlow 数据库设计

本文档以 `../database/init/01-schema.sql` 为准，表名、字段名、索引名均与建表脚本一致。

## 一、业务场景

系统面向研修室预约场景：

- 用户查看分类、研修室和指定日期的可预约时段
- 时段约满后可加入候补队列，候补按先来先服务排队
- 已有预约取消或超时失效后，系统按候补顺序自动递补
- 管理员维护分类、研修室，查询用户，流转预约状态
- 所有预约状态变化需要保证并发下不超卖、不重复落库

## 二、ER 图

```mermaid
erDiagram
    USER ||--o{ RESERVATION : 发起预约
    USER ||--o{ WAITLIST : 加入候补
    USER ||--o{ OPERATION_LOG : 产生操作
    USER ||--o{ USER_NOTIFICATION : 接收通知
    CATEGORY ||--o{ RESOURCE : 包含研修室
    RESOURCE ||--o{ RESOURCE_SLOT : 生成时间段
    RESOURCE_SLOT ||--o{ RESERVATION : 被预约
    RESOURCE_SLOT ||--o{ WAITLIST : 形成候补队列
    WAITLIST ||--o| RESERVATION : 递补生成

    USER {
        bigint user_id PK
        varchar student_number UK
        varchar username UK
        varchar phone UK
        varchar email UK
        varchar password
        varchar role
        varchar status
        int token_version
        datetime created_at
        datetime updated_at
    }

    CATEGORY {
        bigint category_id PK
        varchar name UK
        varchar description
        varchar status
        int token_version
        datetime created_at
        datetime updated_at
    }

    RESOURCE {
        bigint resource_id PK
        bigint category_id FK
        varchar name
        varchar location
        int capacity
        varchar description
        varchar status
        int token_version
        datetime created_at
        datetime updated_at
    }

    RESOURCE_SLOT {
        bigint slot_id PK
        bigint resource_id FK
        date slot_date
        time start_time
        time end_time
        int booking_capacity
        int reserved_count
        int version
        varchar status
        int token_version
        datetime created_at
        datetime updated_at
    }

    RESERVATION {
        bigint reservation_id PK
        bigint user_id FK
        bigint slot_id FK
        bigint source_waitlist_id FK
        varchar request_id
        varchar active_key UK
        varchar remark
        varchar status
        datetime created_at
        datetime cancelled_at
        datetime completed_at
        datetime updated_at
        datetime checked_in_at
        datetime expired_at
    }

    WAITLIST {
        bigint waitlist_id PK
        bigint user_id FK
        bigint resource_id FK
        bigint slot_id FK
        varchar request_id
        varchar active_key UK
        int queue_no
        varchar status
        datetime created_at
        datetime promoted_at
        datetime cancelled_at
        datetime updated_at
    }

    OPERATION_LOG {
        bigint log_id PK
        bigint operator_user_id
        varchar operator_username
        varchar module
        varchar action
        varchar target_type
        varchar target_id
        varchar request_id
        varchar trace_id
        varchar result
        json detail_json
        varchar ip_address
        varchar user_agent
        datetime created_at
    }

    OUTBOX_EVENT {
        bigint event_id PK
        varchar event_key UK
        varchar event_type
        json payload
        varchar status
        int retry_count
        datetime next_retry_at
        datetime created_at
        datetime updated_at
    }

    USER_NOTIFICATION {
        bigint notification_id PK
        bigint user_id FK
        varchar event_key UK
        varchar type
        varchar title
        varchar content
        tinyint is_read
        datetime created_at
    }
```

> 图中的 `FK` 表示业务关联关系。当前 DDL **没有创建真正的外键约束**，只建立了对应索引。

## 三、表结构

### 1. 用户表 `user`

| 字段 | 类型 | 约束 | 说明 |
|---|---|---|---|
| `user_id` | bigint | 主键、自增 | 用户 ID |
| `student_number` | varchar(64) | 唯一、可空 | 学号或工号 |
| `username` | varchar(64) | 非空、唯一 | 登录用户名 |
| `phone` | varchar(20) | 唯一、可空 | 手机号 |
| `email` | varchar(128) | 唯一、可空 | 邮箱 |
| `password` | varchar(255) | 非空 | BCrypt 加密后的密码 |
| `role` | varchar(20) | 非空，默认 `USER` | `USER` / `ADMIN` |
| `status` | varchar(20) | 非空，默认 `ENABLED` | `ENABLED` / `DISABLED` |
| `token_version` | int | 非空，默认 `0` | 令牌版本号；登出、禁用或改角色时递增，使旧 JWT 立即失效 |
| `created_at` | datetime(3) | 非空 | 创建时间 |
| `updated_at` | datetime(3) | 非空 | 更新时间 |

### 2. 分类表 `category`

| 字段 | 类型 | 约束 | 说明 |
|---|---|---|---|
| `category_id` | bigint | 主键、自增 | 分类 ID |
| `name` | varchar(64) | 非空、唯一 | 分类名称 |
| `description` | varchar(255) | 可空 | 分类说明 |
| `status` | varchar(20) | 非空，默认 `ENABLED` | `ENABLED` / `DISABLED` |
| `token_version` | int | 非空，默认 `0` | 令牌版本号；登出、禁用或改角色时递增，使旧 JWT 立即失效 |
| `created_at` | datetime(3) | 非空 | 创建时间 |
| `updated_at` | datetime(3) | 非空 | 更新时间 |

### 3. 研修室表 `resource`

| 字段 | 类型 | 约束 | 说明 |
|---|---|---|---|
| `resource_id` | bigint | 主键、自增 | 研修室 ID |
| `category_id` | bigint | 非空 | 所属分类 |
| `name` | varchar(128) | 非空 | 研修室名称 |
| `location` | varchar(255) | 非空 | 位置 |
| `capacity` | int | 非空，`> 0` | 物理容纳人数 |
| `description` | varchar(500) | 可空 | 说明 |
| `status` | varchar(20) | 非空，默认 `ENABLED` | `ENABLED` / `DISABLED` |
| `token_version` | int | 非空，默认 `0` | 令牌版本号；登出、禁用或改角色时递增，使旧 JWT 立即失效 |
| `created_at` | datetime(3) | 非空 | 创建时间 |
| `updated_at` | datetime(3) | 非空 | 更新时间 |

`capacity` 是房间可容纳人数，不是预约名额。当前业务边界为“单时段排他独占”，一个时段只允许 1 笔有效预约；`resource_slot.booking_capacity` 是**兼容未来多座区扩展的预留字段**，现阶段全链路固定为 `1`。

### 4. 时间段表 `resource_slot`

| 字段 | 类型 | 约束 | 说明 |
|---|---|---|---|
| `slot_id` | bigint | 主键、自增 | 时间段 ID |
| `resource_id` | bigint | 非空 | 研修室 ID |
| `slot_date` | date | 非空 | 预约日期 |
| `start_time` | time | 非空 | 开始时间 |
| `end_time` | time | 非空 | 结束时间，必须晚于开始时间 |
| `booking_capacity` | int | 非空，`> 0`，默认 1 | 兼容未来多座区扩展的预留字段；当前固定为 `1`（单时段排他独占） |
| `reserved_count` | int | 非空，`0 <= reserved_count <= booking_capacity` | 当前已占用数量 |
| `version` | int | 非空，默认 0 | 乐观锁版本号 |
| `status` | varchar(20) | 非空，默认 `AVAILABLE` | `AVAILABLE` / `FULL` / `DISABLED` / `EXPIRED` |
| `created_at` | datetime(3) | 非空 | 创建时间 |
| `updated_at` | datetime(3) | 非空 | 更新时间 |

### 5. 预约表 `reservation`

| 字段 | 类型 | 约束 | 说明 |
|---|---|---|---|
| `reservation_id` | bigint | 主键、自增 | 预约 ID |
| `user_id` | bigint | 非空 | 预约用户 |
| `slot_id` | bigint | 非空 | 时间段 ID |
| `source_waitlist_id` | bigint | 唯一、可空 | 递补来源候补记录 |
| `request_id` | varchar(64) | 非空 | 客户端幂等请求号 |
| `active_key` | varchar(128) | 唯一、可空 | 活跃预约唯一键，`CONFIRMED` 时直接存 `slot_id`，其余状态为 `NULL` |
| `remark` | varchar(500) | 可空 | 备注 |
| `status` | varchar(20) | 非空，默认 `CONFIRMED` | `CONFIRMED` / `CANCELLED` / `COMPLETED` / `EXPIRED` |
| `created_at` | datetime(3) | 非空 | 创建时间 |
| `cancelled_at` | datetime(3) | 可空 | 取消时间 |
| `completed_at` | datetime(3) | 可空 | 完成时间 |
| `updated_at` | datetime(3) | 非空 | 更新时间 |
| `checked_in_at` | datetime(3) | 可空 | 实际签到时间 |
| `expired_at` | datetime(3) | 可空 | 失效时间 |

预约表只保存 `slot_id`，日期、时间和研修室信息通过关联 `resource_slot`、`resource` 查询。

`active_key` 只在预约处于 `CONFIRMED` 时非空，值就是 `slot_id`。取消、完成、失效时 SQL 会显式置为 `NULL`，既保留历史，又允许该时段被重新预约。MySQL 唯一索引允许多个 `NULL`，因此 `uk_reservations_active_key` 在物理层直接保证“同一时段最多 1 笔有效预约”，防超卖不再只依赖更新条件。

### 6. 候补表 `waitlist`

| 字段 | 类型 | 约束 | 说明 |
|---|---|---|---|
| `waitlist_id` | bigint | 主键、自增 | 候补记录 ID |
| `user_id` | bigint | 非空 | 候补用户 |
| `resource_id` | bigint | 非空 | 研修室 ID |
| `slot_id` | bigint | 非空 | 时间段 ID |
| `request_id` | varchar(64) | 非空 | 客户端幂等请求号 |
| `active_key` | varchar(128) | 唯一、可空 | 活跃候补唯一键，格式 `userId:slotId` |
| `queue_no` | int | 非空，`> 0` | 时段内候补序号，从 1 开始 |
| `status` | varchar(20) | 非空，默认 `WAITING` | `WAITING` / `PROMOTED` / `CANCELLED` / `EXPIRED` |
| `created_at` | datetime(3) | 非空 | 加入候补时间 |
| `promoted_at` | datetime(3) | 可空 | 递补时间 |
| `cancelled_at` | datetime(3) | 可空 | 取消时间 |
| `updated_at` | datetime(3) | 非空 | 更新时间 |

递补时按 `queue_no`、`created_at` 取最早一条 `WAITING`，通过条件更新改为 `PROMOTED`，并在 `reservation` 中生成一笔预约。

### 7. 操作日志表 `operation_log`

| 字段 | 类型 | 约束 | 说明 |
|---|---|---|---|
| `log_id` | bigint | 主键、自增 | 日志 ID |
| `operator_user_id` | bigint | 可空 | 操作用户；系统任务可空 |
| `operator_username` | varchar(64) | 可空 | 用户名快照 |
| `module` | varchar(64) | 非空 | 业务模块 |
| `action` | varchar(64) | 非空 | 操作类型 |
| `target_type` | varchar(64) | 可空 | 操作对象类型 |
| `target_id` | varchar(64) | 可空 | 操作对象 ID |
| `request_id` | varchar(64) | 可空 | 业务请求 ID |
| `trace_id` | varchar(64) | 可空 | 链路追踪 ID |
| `result` | varchar(20) | 非空，默认 `SUCCESS` | `SUCCESS` / `FAILURE` |
| `detail_json` | json | 可空 | 操作详情 |
| `ip_address` | varchar(45) | 可空 | 客户端 IP |
| `user_agent` | varchar(512) | 可空 | User-Agent |
| `created_at` | datetime(3) | 非空 | 操作时间 |

> 该表通过 `@AuditLog` + `AuditLogAspect` 切面与有界线程池 `auditExecutor`（核心 2、最大 4、队列 100）异步写入，峰值拒绝只打告警日志，不反压核心预约链路。

### 8. 本地消息表 `outbox_event`

| 字段 | 类型 | 约束 | 说明 |
|---|---|---|---|
| `event_id` | bigint | 主键、自增 | 事件 ID |
| `event_key` | varchar(128) | 非空、唯一 | 业务幂等键，如 `WAITLIST_PROMOTED:101` / `RESERVATION_EXPIRED:201` |
| `event_type` | varchar(64) | 非空 | 事件类型：`WAITLIST_PROMOTED` / `RESERVATION_EXPIRED` |
| `payload` | json | 非空 | 事件快照（接收人、资源/时段信息、预约 ID、`traceId` 等） |
| `status` | varchar(20) | 非空，默认 `PENDING` | `PENDING` / `SENT` / `DEAD` |
| `retry_count` | int | 非空，默认 `0` | 已重试次数 |
| `next_retry_at` | datetime(3) | 非空 | 下次重试时间 |
| `created_at` | datetime(3) | 非空 | 创建时间 |
| `updated_at` | datetime(3) | 非空 | 更新时间 |

### 9. 用户站内通知表 `user_notification`

| 字段 | 类型 | 约束 | 说明 |
|---|---|---|---|
| `notification_id` | bigint | 主键、自增 | 通知 ID |
| `user_id` | bigint | 非空 | 接收用户 ID |
| `event_key` | varchar(128) | 非空、唯一 | 消费端幂等键，复用 `outbox_event.event_key` |
| `type` | varchar(64) | 非空 | 通知类型：`WAITLIST_PROMOTED` / `RESERVATION_EXPIRED` |
| `title` | varchar(128) | 非空 | 通知标题 |
| `content` | varchar(512) | 非空 | 通知正文 |
| `is_read` | tinyint | 非空，默认 `0` | 是否已读：`0` 未读 / `1` 已读 |
| `created_at` | datetime(3) | 非空 | 创建时间 |

## 四、实体关系

| 关系 | 基数 | 说明 |
|---|---|---|
| `category` - `resource` | 1:N | 一个分类包含多个研修室 |
| `resource` - `resource_slot` | 1:N | 一个研修室按日期生成多个时段 |
| `user` - `reservation` | 1:N | 一个用户可以有多笔预约 |
| `resource_slot` - `reservation` | 1:N | 当前单时段排他独占，一个时段最多 1 笔有效预约；`booking_capacity` 为未来多座区扩展预留 |
| `user` - `waitlist` | 1:N | 一个用户可以加入多个时段的候补 |
| `resource_slot` - `waitlist` | 1:N | 一个时段可以有多条候补 |
| `waitlist` - `reservation` | 0..1 | 递补成功后通过 `source_waitlist_id` 关联 |
| `outbox_event` - `user_notification` | 1:0..1 | 通过 `event_key` 唯一键实现消费端幂等投递 |
| `user` - `user_notification` | 1:N | 用户接收多条站内通知 |

## 五、约束与索引

### 5.1 唯一约束

```text
user:
  uk_users_username        (username)
  uk_users_student_number  (student_number)
  uk_users_phone           (phone)
  uk_users_email           (email)

category:
  uk_categories_name       (name)

resource:
  uk_resources_name_location (name, location)

resource_slot:
  uk_resource_slot_time    (resource_id, slot_date, start_time, end_time)

reservation:
  uk_reservations_user_request    (user_id, request_id)
  uk_reservations_active_key      (active_key)
  uk_reservations_source_waitlist (source_waitlist_id)

waitlist:
  uk_waitlists_user_request (user_id, request_id)
  uk_waitlists_slot_queue   (slot_id, queue_no)
  uk_waitlists_active_key   (active_key)

outbox_event:
  uk_outbox_event_key       (event_key)

user_notification:
  uk_notification_event_key (event_key)
```

`(user_id, request_id)` 用于接口幂等：客户端重复提交时返回原记录，不产生第二笔预约/候补。

### 5.2 CHECK 约束

```text
user.role          IN ('USER', 'ADMIN')
user.status        IN ('ENABLED', 'DISABLED')
category.status    IN ('ENABLED', 'DISABLED')
resource.status    IN ('ENABLED', 'DISABLED')
resource.capacity  > 0
resource_slot.booking_capacity > 0
resource_slot.reserved_count  BETWEEN 0 AND booking_capacity
resource_slot.status          IN ('AVAILABLE', 'FULL', 'DISABLED', 'EXPIRED')
resource_slot.end_time        > start_time
waitlist.queue_no > 0
waitlist.status   IN ('WAITING', 'PROMOTED', 'CANCELLED', 'EXPIRED')
reservation.status IN ('CONFIRMED', 'CANCELLED', 'COMPLETED', 'EXPIRED')
operation_log.result IN ('SUCCESS', 'FAILURE')
outbox_event.status  IN ('PENDING', 'SENT', 'DEAD')
outbox_event.retry_count >= 0
user_notification.is_read IN (0, 1)
```

### 5.3 查询索引

```text
user:
  idx_users_role_status (role, status)

category:
  idx_categories_status (status)

resource:
  idx_resources_category_status (category_id, status)
  idx_resources_status_name     (status, name)

resource_slot:
  idx_slots_resource_date_status (resource_id, slot_date, status)
  idx_slots_date_status          (slot_date, status)

reservation:
  idx_reservations_conflict_user_slot_status (user_id, slot_id, status, created_at)
  idx_reservations_slot_status_created        (slot_id, status, created_at)
  idx_reservations_user_status_created        (user_id, status, created_at)
  idx_reservations_status_checkin             (status, checked_in_at, expired_at)

waitlist:
  idx_waitlists_resource_slot_status_queue (resource_id, slot_id, status, queue_no, created_at)
  idx_waitlists_slot_status_queue          (slot_id, status, queue_no, created_at)
  idx_waitlists_user_status_created        (user_id, status, created_at)

operation_log:
  idx_logs_operator_time       (operator_user_id, created_at)
  idx_logs_module_action_time  (module, action, created_at)
  idx_logs_target_time         (target_type, target_id, created_at)
  idx_logs_trace_id            (trace_id)
  idx_logs_request_id          (request_id)

outbox_event:
  idx_outbox_status_retry      (status, next_retry_at, event_id)

user_notification:
  idx_notification_user_read_created (user_id, is_read, created_at)
```

## 六、并发与防超卖

数据库是最终一致性边界。Redis 只做前置拦截，不参与最终判定。

预约时对时段执行条件更新：

```sql
UPDATE resource_slot
SET status         = IF(reserved_count + 1 >= booking_capacity, 'FULL', 'AVAILABLE'),
    reserved_count = reserved_count + 1,
    version        = version + 1,
    updated_at     = CURRENT_TIMESTAMP(3)
WHERE slot_id = ?
  AND status IN ('AVAILABLE', 'FULL')
  AND reserved_count < booking_capacity;
```

注意 `SET` 顺序：`status` 必须在 `reserved_count` 之前计算，否则 MySQL 从左到右赋值时会读到自增后的新值，导致提前置为 `FULL`。

影响行数为 0 表示名额已被抢完，直接返回“时段已满”，不再插入预约。

当前 `booking_capacity` 固定为 `1`，上述条件更新等价于“占用即置 `FULL`”，即单时段排他独占。字段本身保留，用于未来多座区扩展。

预约写入在同一个事务内完成，所有创建入口统一按“先时段行 S、再用户行 U”的顺序加锁：

1. 锁定时段行（`SELECT ... FOR UPDATE`）
2. 锁定用户行，串行化同一用户的直接预约与候补递补
3. 按 `(user_id, request_id)` 幂等复查；这一步必须是两把锁之后的第一个普通读
4. 校验时间段存在、归属、状态和开始时间
5. 校验同一用户同一天时间不重叠
6. 条件更新 `resource_slot` 扣减名额
7. 插入 `reservation`
8. 提交事务；任一步失败回滚名额扣减

`uk_reservations_active_key` 在 `CONFIRMED` 时存 `slot_id`，从物理层保证同一时段最多 1 笔有效预约；条件更新和 CHECK 负责防超卖。两者互为兜底，缺一不可。

## 七、取消、失效与递补

有效时段内取消或失效时，在同一个事务内：

1. 条件更新预约状态为 `CANCELLED` / `EXPIRED`，写入时间字段，并清空 `active_key`
2. `reserved_count` 减 1，`FULL` 恢复为 `AVAILABLE`
3. 对时段加行锁（递补创建还会锁用户行，顺序同样是先时段、后用户），按 `queue_no`、`created_at` 取第一条 `WAITING`
4. 跳过用户不存在、已禁用、已有重叠预约的候补，并标记为 `EXPIRED`
5. 递补成功时创建 `CONFIRMED` 预约，写入 `source_waitlist_id`
6. 候补状态条件更新为 `PROMOTED`，同时清空 `active_key`

候补状态更新必须带 `WHERE status = 'WAITING'`，保证重复执行不会产生多笔预约。

未签到超时由定时任务单独处理：此时时段已经开始，预约置为 `EXPIRED` 并清空 `active_key`，`reserved_count` 减 1，同时时段也置为 `EXPIRED`。该路径不再开放预约，也不触发候补递补，避免产生无法签到的新预约。

取消、失效和状态流转所在事务使用 `READ_COMMITTED`：递补在取消事务尾部执行，若沿用 RR，事务开始时的快照会看不到期间并发直接预约已提交的数据，从而让同一用户落下两笔时间重叠的预约。

## 八、删除与历史数据

当前代码的实际行为：

- 分类：先检查是否存在资源，存在则拒绝删除；否则物理删除
- 研修室：逻辑停用（`DISABLED`），保留历史预约关联
- 用户：逻辑停用（`DISABLED`），并递增 `token_version` 使旧令牌失效
- 预约、候补：不删除，通过状态字段保留历史

> 如果需要保留审计与历史关联，建议后续改为逻辑停用，并补充真正的外键约束或应用层一致性校验。

## 九、状态值

| 对象 | 状态值 |
|---|---|
| 用户 | `ENABLED`、`DISABLED` |
| 分类 | `ENABLED`、`DISABLED` |
| 研修室 | `ENABLED`、`DISABLED` |
| 时间段 | `AVAILABLE`、`FULL`、`DISABLED`、`EXPIRED` |
| 预约 | `CONFIRMED`、`CANCELLED`、`COMPLETED`、`EXPIRED` |
| 候补 | `WAITING`、`PROMOTED`、`CANCELLED`、`EXPIRED` |
| 操作日志结果 | `SUCCESS`、`FAILURE` |
| Outbox 事件状态 | `PENDING`、`SENT`、`DEAD` |
| 站内通知已读 | `0`（未读）、`1`（已读） |

## 十、已知差异与优化项

- DDL 没有建立外键约束，表间关系仅由应用层维护。
- 管理员侧已提供用户、分类、资源、时段、预约、候补与审计日志检索接口；时段汇总报表仍未实现。
- `ReservationTxService.create()` 当前沿用 MySQL 默认 `REPEATABLE READ` 隔离级别；在 50 并发稳态写压测下（见 [testing.md](testing.md)），观测到极低概率（`2 / 141,598 = 0.001%`）的 `uk_reservations_active_key` 相邻键间隙锁死锁，后续可改为与 `cancelReservation` 一致的 `READ_COMMITTED` 并补充死锁重试/错误码映射。
- `OutboxRelayTask`（每 3 秒）与各状态收敛定时任务通过 `resourceflow.scheduling.enabled` 控制；跑自动化并发测试时应设为 `false`。
