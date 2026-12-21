# ResourceFlow 接口文档

本文档与当前 `controller` / `dto` / `vo` 代码保持一致。路径、参数名、返回字段均以代码为准。

## 一、统一约定

- 基础路径：`/api`
- 请求体：`Content-Type: application/json`
- 鉴权：除公开接口外，请求头携带 `Authorization: Bearer <token>`
- 链路标识：请求头可传 `X-TraceId`，不传则服务端生成；响应头会回写同名头，响应体中的 `traceId` 与之对应

### 1.1 公开接口

以下路径无需登录：

- `POST /api/auth/login`
- `POST /api/auth/register`
- `GET /api/categories`
- `GET /api/resources/**`（资源列表、资源详情、时间段查询）
- `GET /actuator/health`（健康检查，仅返回基础状态）
- Swagger / Knife4j 文档路径（生产默认通过 `SPRINGDOC_ENABLED=false` 关闭）

`/api/admin/**` 需要 `ADMIN` 角色，其余接口需要登录。

### 1.2 统一响应结构

所有接口（包括 `void` 返回值）都会被 `GlobalResponseAdvice` 包装为：

```json
{
  "code": "200",
  "message": "success",
  "data": {},
  "traceId": "9f2c1b7e4a6d4c1e8b3a5f7d9c0e1a2b"
}
```

| 字段 | 类型 | 说明 |
|---|---|---|
| `code` | string | 业务码。成功固定 `"200"`；失败为 `ErrorCode` 中的业务码，如 `RESERVATION_3003` |
| `message` | string | 结果消息 |
| `data` | object / array / null | 业务数据 |
| `traceId` | string | 本次请求的追踪 ID |

HTTP 状态码由响应状态行表达，与业务码分开：

- 成功：`200`
- 参数错误：`400`
- 未登录 / 登录失效：`401`
- 权限不足：`403`
- 资源不存在：`404`
- 业务冲突（重复、已满、状态非法）：`409`
- 未处理异常：`500`

错误示例：

```json
{
  "code": "RESERVATION_3003",
  "message": "该时段已约满，可加入候补",
  "data": null,
  "traceId": "9f2c1b7e4a6d4c1e8b3a5f7d9c0e1a2b"
}
```

### 1.3 时间与分页格式

- 日期：`yyyy-MM-dd`
- 时间：`HH:mm:ss`
- 日期时间：ISO-8601，例如 `2026-11-01T09:00:00`
- 分页返回统一为：

```json
{
  "records": [],
  "page": 1,
  "pageSize": 10,
  "total": 0
}
```

请求 DTO 的字段约束由 Bean Validation 声明；校验失败返回 `400 COMMON_0001`，`message` 为首个字段错误提示。

## 二、认证

### 2.1 注册

`POST /api/auth/register`

请求体：

```json
{
  "username": "zhangsan",
  "password": "123456",
  "phone": "13800138000",
  "studentNumber": "2023010101"
}
```

| 字段 | 类型 | 必填 | 说明 |
|---|---|---|---|
| `username` | string | 是 | 登录用户名，唯一 |
| `password` | string | 是 | 明文密码，服务端使用 BCrypt 加密后保存 |
| `phone` | string | 否 | 手机号，唯一 |
| `studentNumber` | string | 否 | 学号/工号，唯一 |

响应 `data` 为 `null`。注册成功后不会自动登录。

可能错误：

- `409 AUTH_1003`：用户名已存在
- `500 COMMON_0009`：手机号或学号违反唯一约束等未处理异常

### 2.2 登录

`POST /api/auth/login`

请求体：

```json
{
  "username": "admin",
  "password": "123456"
}
```

响应 `data`：

```json
{
  "username": "admin",
  "token": "eyJhbGciOiJIUzI1NiJ9...",
  "userId": 1,
  "role": "ADMIN"
}
```

| 字段 | 类型 | 说明 |
|---|---|---|
| `username` | string | 用户名 |
| `token` | string | JWT，默认有效期 2 小时 |
| `userId` | long | 用户 ID |
| `role` | string | `USER` / `ADMIN` |

可能错误：

- `401 AUTH_1001`：用户不存在或密码错误（统一提示，避免枚举用户名）
- `403 AUTH_1002`：用户已被禁用
- `429 COMMON_0004`：触发登录防爆破限流（同 IP 或同 IP+用户名超出窗口限制）

种子数据中的账号密码统一为 `123456`，例如 `admin / 123456`、`lisi / 123456`。

### 2.3 登出

`POST /api/auth/logout`

需要登录。递增当前用户的 `token_version`，使此前签发的所有 JWT 立即失效；响应 `data` 为 `null`。

## 三、分类

### 3.1 查询分类列表

`GET /api/categories`

无参数，返回全部分类，按 `categoryId` 升序。

响应 `data`：

```json
[
  {
    "categoryId": 1,
    "name": "小型研讨室",
    "description": "4-8 人，适合小组讨论、项目复盘",
    "createdAt": "2026-09-01T09:10:00",
    "updatedAt": "2026-09-01T09:10:00",
    "status": "ENABLED"
  }
]
```

### 3.2 新增分类（管理员）

`POST /api/admin/categories`

请求体：

```json
{
  "name": "学习资料",
  "description": "用于存放学习资料的分类"
}
```

响应 `data` 为 `null`。分类名重复返回 `409 CATEGORY_2002`。

### 3.3 修改分类（管理员）

`PUT /api/admin/categories/{categoryId}`

路径参数：`categoryId`（long）

请求体同新增分类。响应 `data` 为 `null`。

### 3.4 删除分类（管理员）

`DELETE /api/admin/categories/{categoryId}`

响应 `data` 为 `null`。分类下存在资源时返回 `409 CATEGORY_2003`。

### 3.5 启用/停用分类（管理员）

`PATCH /api/admin/categories/{categoryId}/status?status=ENABLED`

| 参数 | 位置 | 类型 | 说明 |
|---|---|---|---|
| `categoryId` | path | long | 分类 ID |
| `status` | query | string | `ENABLED` / `DISABLED`（大小写不敏感） |

响应 `data` 为 `null`。

## 四、资源

### 4.1 资源列表

`GET /api/resources`

| 参数 | 类型 | 必填 | 默认 | 说明 |
|---|---|---|---|---|
| `name` | string | 否 | - | 名称模糊匹配 |
| `categoryId` | long | 否 | - | 分类 ID |
| `status` | string | 否 | - | `ENABLED` / `DISABLED` |
| `page` | long | 否 | 1 | 页码 |
| `pageSize` | long | 否 | 20 | 每页条数 |

响应 `data`：

```json
{
  "records": [
    {
      "resourceId": 1,
      "name": "A101 小型研讨室",
      "categoryName": null,
      "description": "白板 + 65 寸投屏，适合 4-6 人讨论",
      "categoryId": 1,
      "status": "ENABLED",
      "createdAt": "2026-09-05T09:30:00",
      "updatedAt": "2026-09-05T09:30:00",
      "location": "图书馆 1 楼 A101",
      "capacity": 6
    }
  ],
  "page": 1,
  "pageSize": 20,
  "total": 1
}
```

> `categoryName` 由 `category` 表关联查询填充；分类不存在时为 `null`。

### 4.2 资源详情

`GET /api/resources/{resourceId}`

响应 `data` 为资源对象，字段同资源列表。资源不存在返回 `404 RESOURCE_2101`；资源存在但分类已不存在时，`categoryName` 为 `null`。

### 4.3 新增资源（管理员）

`POST /api/admin/resources`

请求体：

```json
{
  "name": "A101 小型研讨室",
  "description": "白板 + 65 寸投屏",
  "categoryId": 1,
  "location": "图书馆 1 楼 A101",
  "capacity": 6
}
```

响应 `data` 为 `null`。`name`、`location` 不能为空，`capacity` 必须大于 0，`categoryId` 必须存在。

### 4.4 修改资源（管理员）

`PATCH /api/admin/resources/{resourceId}`

请求体同新增资源，响应 `data` 为 `null`。

### 4.5 删除资源（管理员）

`DELETE /api/admin/resources/{resourceId}`

响应 `data` 为 `null`。资源不存在返回 `404 RESOURCE_2101`。当前删除是逻辑停用，保留历史预约关联。

启用/停用使用 `PATCH /api/admin/resources/{resourceId}/status?status=ENABLED`，状态支持 `ENABLED` / `DISABLED`。

## 五、时间段

> `bookingCapacity` 为**兼容未来多座区扩展的预留字段**。当前业务边界为“单时段排他独占”，全链路固定为 `1`；新增时段时传其他值返回 `400 COMMON_0001`，不传则按 `1` 处理。

### 5.1 分页查询时间段

`GET /api/resources/slots`

| 参数 | 类型 | 必填 | 默认 | 说明 |
|---|---|---|---|---|
| `resourceId` | long | 否 | - | 研修室 ID |
| `slotDate` | date | 否 | - | 日期，`yyyy-MM-dd` |
| `startTime` | time | 否 | - | 开始时间下限，`HH:mm:ss` |
| `endTime` | time | 否 | - | 结束时间上限，`HH:mm:ss` |
| `status` | string | 否 | - | `AVAILABLE` / `FULL` / `DISABLED` / `EXPIRED` |
| `page` | int | 否 | 1 | 页码 |
| `pageSize` | int | 否 | 10 | 每页条数 |

响应 `data` 中的 `records` 为 `ResourceSlot` 实体：

```json
{
  "slotId": 4,
  "resourceId": 1,
  "startTime": "08:30:00",
  "endTime": "10:00:00",
  "slotDate": "2026-11-01",
  "bookingCapacity": 1,
  "reservedCount": 0,
  "version": 0,
  "status": "AVAILABLE",
  "createdAt": "2026-10-28T20:01:03",
  "updatedAt": "2026-10-28T20:01:03"
}
```

### 5.2 查询某研修室某天的全部时间段

`GET /api/resources/{resourceId}/slots?date=2026-11-01`

响应 `data`：

```json
{
  "resourceId": 1,
  "slotDate": "2026-11-01",
  "slots": [
    {
      "slotId": 4,
      "resourceId": 1,
      "startTime": "08:30:00",
      "endTime": "10:00:00",
      "slotDate": "2026-11-01",
      "bookingCapacity": 1,
      "reservedCount": 0,
      "version": 0,
      "status": "AVAILABLE",
      "createdAt": "2026-10-28T20:01:03",
      "updatedAt": "2026-10-28T20:01:03"
    }
  ]
}
```

> `slotDate` 类型为 `LocalDate`，序列化格式为 `yyyy-MM-dd`。

## 六、预约

### 6.1 创建预约

`POST /api/reservations`

请求体：

```json
{
  "resourceId": 1,
  "slotId": 4,
  "requestId": "req-20261101-u1-01",
  "remark": "项目讨论"
}
```

| 字段 | 类型 | 必填 | 说明 |
|---|---|---|---|
| `resourceId` | long | 是 | 研修室 ID |
| `slotId` | long | 是 | 时间段 ID |
| `requestId` | string | 是 | 幂等号，1-64 位，仅允许字母、数字、`_`、`-` |
| `remark` | string | 否 | 备注 |

业务规则：

- 研修室必须处于 `ENABLED` 状态；时间段必须存在、属于该研修室、状态为 `AVAILABLE` 或 `FULL`，且尚未开始
- 同一用户同一天内，活跃预约时间不能重叠
- 同一用户相同 `requestId` 重复提交返回同一笔预约；该规则不受时段后续开始或停用影响
- 相同 `requestId` 用于其他资源或时段时返回 `409 RESERVATION_3009`
- 名额扣减使用数据库条件更新，Redis 只做前置拦截

响应 `data`：

```json
{
  "reservationId": 14,
  "userId": 2,
  "resourceId": 1,
  "resourceName": "A101 小型研讨室",
  "slotId": 4,
  "slotDate": "2026-11-01",
  "startTime": "08:30:00",
  "endTime": "10:00:00",
  "status": "CONFIRMED",
  "remark": "项目讨论",
  "createdAt": "2026-10-31T10:00:00",
  "cancelledAt": null,
  "completedAt": null,
  "checkedInAt": null,
  "checkinDeadline": "2026-11-01T08:45:00",
  "canCheckIn": false
}
```

可能错误：

- `409 RESERVATION_3003`：时段已满
- `409 RESERVATION_3005`：与已有预约时间冲突
- `400 COMMON_0001`：参数缺失、时段不存在、时段不可预约、已开始等

### 6.2 查询预约详情

`GET /api/reservations/{reservationId}`

普通用户只能查询自己的预约，管理员可查询任意预约。

- 预约不存在：`404 RESERVATION_3001`
- 越权：`403 RESERVATION_3002`

### 6.3 查询我的预约

`GET /api/reservations/my`

| 参数 | 类型 | 必填 | 默认 | 说明 |
|---|---|---|---|---|
| `status` | string | 否 | - | `CONFIRMED` / `CANCELLED` / `COMPLETED` / `EXPIRED` |
| `startDate` | date | 否 | - | 创建时间起（含），`yyyy-MM-dd` |
| `endDate` | date | 否 | - | 创建时间止（含），`yyyy-MM-dd` |
| `page` | int | 否 | 1 | 页码 |
| `pageSize` | int | 否 | 10 | 每页条数 |

响应 `data` 为 `PageResult<ReservationVO>`。

### 6.4 取消预约

`POST /api/reservations/{reservationId}`

无请求体。

状态必须为 `CONFIRMED`，取消后：

- 预约状态置为 `CANCELLED`
- 回补时间段名额
- 同步触发候补递补

响应 `data` 为更新后的 `ReservationVO`。

> 响应中没有 `promotedReservationId` 字段；递补结果需要查询候补记录或时间段。

### 6.5 完成预约

`POST /api/reservations/{reservationId}/complete`

状态必须为 `CONFIRMED`；普通用户还要求已经签到，且当前时间在时间段内。完成后名额不回补。

### 6.6 签到

`POST /api/reservations/{reservationId}/checkin`

状态必须为 `CONFIRMED`，且当前时间在：

```text
[slot.startTime, slot.startTime + check-in-grace-minutes]
```

默认宽限 15 分钟。响应 `data` 为 `true`。

### 6.7 预约状态机

```text
CONFIRMED -> CANCELLED
CONFIRMED -> COMPLETED
CONFIRMED -> EXPIRED
```

`CANCELLED`、`COMPLETED`、`EXPIRED` 为终态。

- `CANCELLED` / `EXPIRED` 回补名额
- `COMPLETED` 不回补名额

## 七、候补

### 7.1 加入候补

`POST /api/waitlists`

请求体：

```json
{
  "slotId": 5,
  "requestId": "req-wl-20261101-u3-01"
}
```

| 字段 | 类型 | 必填 | 说明 |
|---|---|---|---|
| `slotId` | long | 是 | 时间段 ID |
| `requestId` | string | 是 | 幂等号，非空 |

响应 `data`：

```json
{
  "waitlistId": 9,
  "slotId": 5,
  "status": "WAITING",
  "queueNo": 1
}
```

说明：

- 研修室必须处于 `ENABLED` 状态，时段尚未开始且确实已经约满
- 同一用户不能重复加入同一时间段的候补
- 已有该时段的活跃预约时不能加入候补
- 相同 `requestId` 重试返回原候补，包括已取消、已过期或已递补的记录
- 相同 `requestId` 用于其他时段时返回 `409 WAITLIST_4005`

可能错误：

- `409 WAITLIST_4002`：已在候补队列中
- `409 WAITLIST_4003`：已预约该时段
- `409 WAITLIST_4005`：requestId 已用于其他候补请求
- `404 RESOURCE_2101`：时间段不存在（复用资源不存在错误码）

### 7.2 查询我的候补

`GET /api/waitlists/me`

| 参数 | 类型 | 必填 | 默认 | 说明 |
|---|---|---|---|---|
| `status` | string | 否 | - | `WAITING` / `PROMOTED` / `CANCELLED` / `EXPIRED` |
| `page` | int | 否 | 1 | 页码 |
| `pageSize` | int | 否 | 10 | 每页条数 |

响应 `data` 为 `PageResult<WaitListDetailVO>`，记录字段：

```json
{
  "waitlistId": 9,
  "userId": 3,
  "studentNumber": "2023010102",
  "username": "wangfang",
  "slotId": 5,
  "slotDate": "2026-11-01",
  "startTime": "14:00:00",
  "endTime": "15:30:00",
  "resourceId": 1,
  "resourceName": "A101 小型研讨室",
  "requestId": "req-wl-20261101-u3-01",
  "queueNo": 1,
  "status": "WAITING",
  "createdAt": "2026-10-31T10:01:00",
  "promotedAt": null,
  "cancelledAt": null,
  "updatedAt": "2026-10-31T10:01:00"
}
```

分页参数由 Bean Validation 校验：`page >= 1`，`pageSize` 取值 `1 ~ 100`，越界返回 `400 COMMON_0001`。

### 7.3 查询候补详情

`GET /api/waitlists/{waitlistId}`

仅候补记录所属用户可以查询；记录不存在或不属于当前用户时统一返回 `404 WAITLIST_4001`，不泄露记录是否存在。

响应 `data` 字段同 7.2 的单条记录。

### 7.4 取消候补

`PATCH /api/waitlists/{waitlistId}/cancel`

无请求体。只有 `WAITING` 状态可以取消。

响应 `data` 为 `null`。记录不存在、不属于当前用户或状态已变化时返回 `404 WAITLIST_4001` / `409 WAITLIST_4004`。

### 7.5 候补状态机

```text
WAITING -> PROMOTED
WAITING -> CANCELLED
WAITING -> EXPIRED
```

递补由取消/过期预约在同一事务内同步触发：

- 按 `queue_no`、`created_at` 取第一条 `WAITING`
- 用户不存在、已禁用、已有冲突预约时标记为 `EXPIRED` 并继续取下一条
- 递补成功生成新的 `CONFIRMED` 预约，并写入 `source_waitlist_id`

## 八、当前用户

### 8.1 查询自己的信息

`GET /api/users/me`

响应 `data`：

```json
{
  "userId": 2,
  "studentNumber": "2023010101",
  "username": "lisi",
  "phone": "13800000002",
  "email": "lisi@stu.resourceflow.edu.cn",
  "role": "USER",
  "status": "ENABLED",
  "createdAt": "2026-09-03T10:12:30",
  "updatedAt": "2026-09-03T10:12:30"
}
```

### 8.2 修改自己的信息

`PATCH /api/users/me`

请求体：

```json
{
  "username": "lisi",
  "studentNumber": "2023010101",
  "email": "lisi@stu.resourceflow.edu.cn",
  "phone": "13800000002"
}
```

响应 `data` 为 `true`。

### 8.3 删除自己

`DELETE /api/users/me`

响应 `data` 为 `true`。

> 当前实现为逻辑停用（`DISABLED`），并递增 `token_version` 使旧令牌失效。

### 8.4 站内通知

#### 8.4.1 分页查询我的通知

`GET /api/notifications/me`

查询参数：`unreadOnly`（`true` 仅未读，`false` 或省略查询全部）、`page`（默认 1）、`pageSize`（默认 10，最大 100）。

响应 `data` 为 `PageResult<NotificationVO>`，按创建时间倒序排列。

#### 8.4.2 查询未读红点数

`GET /api/notifications/unread-count`

响应 `data` 为未读通知数量（long）。

#### 8.4.3 标记单条通知已读

`PATCH /api/notifications/{notificationId}/read`

校验通知归属当前用户后置为已读；重复标记幂等成功，响应 `data` 为 `null`。通知不存在或不属于当前用户返回 `404 NOTIFICATION_6001`。

#### 8.4.4 全部标记已读

`POST /api/notifications/read-all`

将当前用户全部未读通知置为已读，响应 `data` 为本次实际更新数量（int）。

## 九、管理员接口

### 9.1 分页查询用户

`GET /api/admin/users`

查询参数：`username`（模糊匹配）、`studentNumber`（精确匹配）、`status`（`ENABLED` / `DISABLED`）、`page`（默认 1）、`pageSize`（默认 10，最大 100）。

响应 `data` 为 `PageResult<UserVO>`。

### 9.2 查询用户详情

`GET /api/admin/users/{userId}`

响应 `data` 为 `UserVO`。

### 9.3 修改用户角色

`PATCH /api/admin/users/{userId}/role?role=ADMIN`

| 参数 | 位置 | 类型 | 说明 |
|---|---|---|---|
| `userId` | path | long | 用户 ID |
| `role` | query | string | `USER` / `ADMIN`（大小写不敏感） |

响应 `data` 为 `true`。

### 9.4 修改用户状态

`PATCH /api/admin/users/{userId}/status?status=ENABLED`

| 参数 | 位置 | 类型 | 说明 |
|---|---|---|---|
| `userId` | path | long | 用户 ID |
| `status` | query | string | `ENABLED` / `DISABLED`（大小写不敏感） |

响应 `data` 为 `true`。

### 9.5 删除用户

`DELETE /api/admin/users/{userId}`

响应 `data` 为 `true`。

### 9.6 修改预约状态

`PATCH /api/admin/reservations/{reservationId}/status?status=COMPLETED`

| 参数 | 位置 | 类型 | 说明 |
|---|---|---|---|
| `reservationId` | path | long | 预约 ID |
| `status` | query | string | 目标状态，仅支持 `CANCELLED` / `COMPLETED`（`EXPIRED` 仅由系统超时自动流转，不支持手动设置） |

响应 `data` 为 `ReservationVO`。非法流转返回 `409 RESERVATION_3006` 或 `400 COMMON_0001`。

### 9.7 取消预约

`POST /api/admin/reservations/{reservationId}/cancel`

无请求体；当前不支持取消原因持久化。响应 `data` 为 `ReservationVO`。

### 9.8 代签到

`PATCH /api/admin/reservations/{reservationId}/check-in`

响应 `data` 为 `true`。

### 9.9 管理员分页查询预约

`GET /api/admin/reservations`

查询参数支持 `status`、`studentNumber`、`resourceName`、`startDate`、`endDate`、`page`、`pageSize`。日期按预约创建时间过滤，`resourceName` 为模糊匹配。

### 9.10 管理员分页查询候补

`GET /api/admin/waitlists`

查询参数支持 `status`、`studentNumber`、`resourceName`、`startDate`、`endDate`、`page`、`pageSize`。日期按加入候补时间过滤。

### 9.11 管理员取消候补

`PATCH /api/admin/waitlists/{waitlistId}/cancel`

仅 `WAITING` 可取消；成功后将状态置为 `CANCELLED` 并清空 `active_key`，响应 `data` 为 `null`。记录不存在返回 `404 WAITLIST_4001`，状态已变化返回 `409 WAITLIST_4004`。

### 9.12 管理员修改时段状态

`PATCH /api/admin/slots/{slotId}/status?status=DISABLED`

| 参数 | 位置 | 类型 | 说明 |
|---|---|---|---|
| `slotId` | path | long | 时段 ID |
| `status` | query | string | `ENABLED` / `DISABLED` |

启用时根据当前占用情况恢复为 `AVAILABLE` 或 `FULL`，并使用版本号防止并发覆盖。响应 `data` 为 `ResourceSlotVO`。

### 9.13 管理员批量生成时段

`POST /api/admin/slots/generate?startDate=2026-12-21&endDate=2026-12-28`

查询参数 `startDate`、`endDate` 均为可选（ISO 日期 `yyyy-MM-dd`），缺省时使用默认未来窗口。按 `resourceflow.slot.templates` 为所有已启用研修室幂等补齐缺失时段，响应 `data` 为本次新增数量（int）。

### 9.14 管理员分页查询操作审计日志

`GET /api/admin/operation-logs`

查询参数支持 `operatorUserId`、`module`、`action`、`targetType`、`targetId`、`traceId`、`result`（`SUCCESS` / `FAILURE`）、`startDate`、`endDate`、`page`（默认 1）、`pageSize`（默认 10，最大 100）。响应 `data` 为 `PageResult<OperationLogVO>`，按操作时间倒序排列。

## 十、数据模型

### 10.1 ReservationVO

| 字段 | 类型 | 说明 |
|---|---|---|
| `reservationId` | long | 预约 ID |
| `userId` | long | 用户 ID |
| `studentNumber` | string | 预约人学号（列表查询填充） |
| `username` | string | 预约人用户名（列表查询填充） |
| `resourceId` | long | 研修室 ID |
| `resourceName` | string | 研修室名称 |
| `slotId` | long | 时间段 ID |
| `slotDate` | date | 预约日期 |
| `startTime` | time | 开始时间 |
| `endTime` | time | 结束时间 |
| `status` | string | `CONFIRMED` / `CANCELLED` / `COMPLETED` / `EXPIRED` |
| `remark` | string | 备注 |
| `createdAt` | datetime | 创建时间 |
| `cancelledAt` | datetime | 取消时间 |
| `completedAt` | datetime | 完成时间 |
| `expiredAt` | datetime | 过期时间 |
| `checkedInAt` | datetime | 签到时间 |
| `checkinDeadline` | datetime | 签到截止时间 |
| `canCheckIn` | boolean | 当前是否可签到 |

### 10.2 UserVO

`userId`、`studentNumber`、`username`、`phone`、`email`、`role`、`status`、`createdAt`、`updatedAt`。

### 10.3 WaitlistVO

`waitlistId`、`slotId`、`status`、`queueNo`。

### 10.4 WaitListDetailVO

`waitlistId`、`userId`、`studentNumber`、`username`、`slotId`、`slotDate`、`startTime`、`endTime`、`resourceId`、`resourceName`、`requestId`、`queueNo`、`status`、`createdAt`、`promotedAt`、`cancelledAt`、`updatedAt`。

### 10.5 NotificationVO

`notificationId`、`type`、`title`、`content`、`isRead`（0 未读 / 1 已读）、`createdAt`。

### 10.6 OperationLogVO

`logId`、`operatorUserId`、`operatorUsername`、`module`、`action`、`targetType`、`targetId`、`requestId`、`traceId`、`result`、`detailJson`、`ipAddress`、`userAgent`、`createdAt`。

## 十一、错误码

| 业务码 | HTTP | 含义 |
|---|---|---|
| `COMMON_0001` | 400 | 请求参数不合法 |
| `COMMON_0002` | 401 | 未登录或登录状态已失效 |
| `COMMON_0003` | 403 | 无权执行该操作 |
| `COMMON_0004` | 429 | 请求过于频繁，请稍后再试 |
| `COMMON_0009` | 500 | 服务器内部错误 |
| `COMMON_0010` | 404 | 请求的资源不存在 |
| `AUTH_1001` | 401 | 用户名或密码错误 |
| `AUTH_1002` | 403 | 用户已被禁用 |
| `AUTH_1003` | 409 | 用户名已存在 |
| `USER_1101` | 404 | 用户不存在 |
| `CATEGORY_2001` | 404 | 分类不存在 |
| `CATEGORY_2002` | 409 | 分类名称已存在 |
| `CATEGORY_2003` | 409 | 分类下存在资源，无法删除 |
| `RESOURCE_2101` | 404 | 资源不存在 |
| `RESOURCE_2102` | 409 | 资源时段已被并发修改，请刷新后重试 |
| `RESOURCE_2103` | 404 | 资源时段不存在 |
| `RESOURCE_2104` | 409 | 同名同位置的研修室已存在 |
| `RESERVATION_3001` | 404 | 预约不存在 |
| `RESERVATION_3002` | 403 | 无权操作他人的预约 |
| `RESERVATION_3003` | 409 | 该时段已约满，可加入候补 |
| `RESERVATION_3004` | 500 | 创建预约失败 |
| `RESERVATION_3005` | 409 | 该时段与已有预约冲突 |
| `RESERVATION_3006` | 409 | 当前预约状态不允许该操作 |
| `RESERVATION_3007` | 409 | 预约状态已被并发修改，请刷新后重试 |
| `RESERVATION_3008` | 409 | 请求正在处理中，请稍后重试 |
| `RESERVATION_3009` | 409 | requestId 已用于其他预约请求 |
| `WAITLIST_4001` | 404 | 候补记录不存在 |
| `WAITLIST_4002` | 409 | 你已在该时段的候补队列中 |
| `WAITLIST_4003` | 409 | 你已预约该时段 |
| `WAITLIST_4004` | 409 | 当前候补状态不允许该操作 |
| `WAITLIST_4005` | 409 | requestId 已用于其他候补请求 |
| `NOTIFICATION_6001` | 404 | 通知不存在 |

## 十二、尚未实现的接口

以下能力当前没有对应接口或持久化实现：

- 管理员查询时段预约/候补汇总报表
- 取消预约响应中的 `promotedReservationId`
- 取消原因持久化
- Token 刷新接口（前端模板保留的 refresh 调用不属于当前后端契约）

## 十三、定时任务

| 任务 | 频率 | 行为 |
|---|---|---|
| `OutboxRelayTask#relay` | 每 3 秒（fixedDelay） | 扫描 `PENDING` 且到达重试时间的 `outbox_event`，幂等写入 `user_notification` 并标记 `SENT`；失败按退避重试，超过 5 次置为 `DEAD` |
| `ReservationStatusTask#expiredNoShow` | 每 10 分钟（fixedDelay） | 将超过签到宽限期仍未签到的 `CONFIRMED` 预约置为 `EXPIRED`，清空 `active_key`、回补占用计数并将时段置为 `EXPIRED`；同时写入 `RESERVATION_EXPIRED` Outbox 事件 |
| `ReservationStatusTask#completeFinishedReservations` | 每 10 分钟（fixedDelay） | 将已签到且时间段已结束的 `CONFIRMED` 预约置为 `COMPLETED` |
| `ResourceSlotTask#expiredSlots` | 每 10 分钟（fixedDelay） | 将已结束的 AVAILABLE/FULL 时段收敛为 EXPIRED |
| `ResourceSlotTask#generateResourceSlots` | 每天 12:00 | 按配置模板为未来日期生成时段，唯一索引配合 INSERT IGNORE 防重复 |
| `WaitlistTask#expiredWaitlists` | 每 10 分钟（fixedDelay） | 将已到时但仍在等待的候补置为 EXPIRED 并清空 active_key |
