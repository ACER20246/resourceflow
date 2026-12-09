# ResourceFlow 本机开发与测试指南

本文覆盖本机跑通项目、手工验证接口、自动化测试和 JMeter 压测。接口字段以 [api.md](api.md) 为准，表结构以 [er.md](er.md) 和 `../database/init/01-schema.sql` 为准。

## 一、环境准备

| 依赖 | 建议版本 | 说明 |
|---|---|---|
| JDK | 21 | `pom.xml` 中 `java.version=21` |
| Maven | 3.9+ | 仓库没有 `mvnw` |
| Docker Desktop | 较新版本 | 启动 MySQL 与 Redis |
| MySQL 客户端 | 可选 | 已安装时可直接连接 localhost:3306 |
| JMeter | 5.6.3 | 仅压测需要，且必须用 JDK 21 运行 |

IDEA：`Project SDK` 选 JDK 21；开启 Lombok 注解处理（`Settings → Build, Execution, Deployment → Compiler → Annotation Processors`）。

## 二、端口、数据库与 Profile

### 2.1 端口

| 服务 | 地址 | 来源 |
|---|---|---|
| 应用 | `http://localhost:8080` | Spring Boot 默认端口 |
| MySQL | `localhost:3306` | `compose.yaml` 与 dev/test 配置一致 |
| Redis | `localhost:6379` | `compose.yaml` |

> 当前容器映射与应用配置均为 3306；如果本机已有其他 MySQL 实例，需要同时调整 Compose 映射和应用端口。

### 2.2 Profile

| Profile | 配置文件 | MySQL 库 | Redis db | 用途 |
|---|---|---|---|---|
| `dev` | `application-dev.yml` | `resourceflow` | 0 | 本机开发、手工联调 |
| `test` | `application-test.yml` | `resourceflow_test` | 2 | 集成测试、并发测试；关闭定时任务 |
| `prod` | `application-prod.yml` | 由 `DB_NAME` 决定，默认 `resourceflow` | 由 `REDIS_DATABASE` 决定，默认 0 | 部署；密钥和数据库账号从环境变量注入 |

`application.yml` 默认激活 `prod`，没有环境变量时会拒绝启动。本机开发请显式指定：

```powershell
mvn spring-boot:run "-Dspring-boot.run.profiles=dev"
```

运行集成测试前要保证 `resourceflow_test` 已建表；手工联调数据只插入 dev 使用的 `resourceflow`。生产至少配置 `JWT_SECRET_KEY`、`DB_USERNAME`、`DB_PASSWORD`，不要导入固定密码的种子管理员。

## 三、启动依赖

### 3.1 启动 MySQL 与 Redis

```powershell
docker compose up -d
docker compose ps          # 两个服务应为 healthy
docker compose logs -f mysql
docker compose down        # 停止，保留数据
docker compose down -v     # 连同数据卷删除，会清库
```

首次启动 MySQL 需要十几秒。

### 3.2 端口冲突处理

默认使用 `3306:3306`。本机 3306 已被占用时，可改成例如 `3307:3306`，并同步修改 `application-dev.yml` 与 `application-test.yml` 的 `port`；不能只改其中一侧。

## 四、初始化数据库

### 4.1 建库

compose 只自动创建 `MYSQL_DATABASE` 指定的 `resourceflow`：

```powershell
docker compose exec -T mysql mysql -uroot -p6666 -e "CREATE DATABASE IF NOT EXISTS resourceflow CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;"
docker compose exec -T mysql mysql -uroot -p6666 -e "CREATE DATABASE IF NOT EXISTS resourceflow_test CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;"
```

密码来自 `compose.yaml` 的 `MYSQL_ROOT_PASSWORD: "6666"`；改过则下面所有命令同步替换。`01-schema.sql` 只有 `CREATE TABLE`，不含 `CREATE DATABASE`。

### 4.2 建表

```powershell
Get-Content .\database\init\01-schema.sql -Raw | docker compose exec -T mysql mysql -uroot -p6666 resourceflow
Get-Content .\database\init\01-schema.sql -Raw | docker compose exec -T mysql mysql -uroot -p6666 resourceflow_test
```

### 4.3 导入演示数据（仅开发库）

```powershell
Get-Content .\database\seed\02-seed.sql -Raw | docker compose exec -T mysql mysql -uroot -p6666 resourceflow
```

`02-seed.sql` 用固定主键，**不幂等**，重复执行会主键冲突。测试库不要导种子数据，`ReservationConcurrencyTest` 会自行造数。

### 4.4 验证

```powershell
docker compose exec -T mysql mysql -uroot -p6666 -e "SHOW TABLES FROM resourceflow;"
docker compose exec -T mysql mysql -uroot -p6666 -e "SELECT COUNT(*) AS users FROM resourceflow.user;"
```

预期 7 张表（`user`、`category`、`resource`、`resource_slot`、`reservation`、`waitlist`、`operation_log`），用户数 8。

## 五、启动应用

```powershell
# 开发模式
mvn spring-boot:run "-Dspring-boot.run.profiles=dev"

# 打包后运行
mvn clean package -DskipTests
java -jar target/resourceflow-0.0.1-SNAPSHOT.jar --spring.profiles.active=dev
```

看到 `Tomcat started on port 8080` 即启动成功。

| 地址 | 说明 |
|---|---|
| `http://localhost:8080/swagger-ui/index.html` | Swagger UI |
| `http://localhost:8080/doc.html` | Knife4j |
| `http://localhost:8080/v3/api-docs` | OpenAPI JSON |

以上在 `SecurityConfig` 中均为匿名可访问。

JWT 配置在 `application.yml`，默认有效期 2 小时：

```yaml
resourceflow:
  jwt:
    secret-key: ${JWT_SECRET_KEY:default_32byte_key_1234567890123456}
    jwtExpirationMillis: 7200000
```

覆盖密钥：先 `$env:JWT_SECRET_KEY = "至少 32 字节的随机字符串"`，再启动应用。

## 六、种子账号

`02-seed.sql` 中账号密码统一为 `123456`。

| userId | username | role | status | 说明 |
|---|---|---|---|---|
| 1 | `admin` | ADMIN | ENABLED | 管理员 |
| 2 | `lisi` | USER | ENABLED | 普通用户 |
| 3 | `wangfang` | USER | ENABLED | 普通用户 |
| 4 | `zhaolei` | USER | ENABLED | 普通用户 |
| 5 | `chenjing` | USER | ENABLED | 普通用户 |
| 6 | `liuyang` | USER | ENABLED | 普通用户 |
| 7 | `sunqi` | USER | ENABLED | 普通用户 |
| 8 | `zhoumin` | USER | DISABLED | 已禁用，用于验证 403 |

密码存为 `{bcrypt}...`，由 `DelegatingPasswordEncoder` 解析，不要去掉前缀。

## 七、手工接口冒烟

前提：应用跑在 `8080`、`dev` profile、已导入 `02-seed.sql`。用 `test` profile 时把下文库名换成 `resourceflow_test`。

### 7.1 登录并保存 token

```powershell
$login = Invoke-RestMethod -Method Post `
  -Uri "http://localhost:8080/api/auth/login" `
  -ContentType "application/json" `
  -Body '{"username":"lisi","password":"123456"}'

$token = $login.data.token
$headers = @{ Authorization = "Bearer $token" }
$login.data
```

`token` 在统一结构的 `data` 下，不是顶层字段；`userId=2`、`role=USER`。

### 7.2 准备一个未来时间段

种子时段是 `2026-11-01` / `2026-11-02`，已过期，直接预约会报“不能预约已开始的时间段”。当前没有创建时段的接口，只能插库：

```powershell
$sql = @"
INSERT INTO resource_slot
  (resource_id, slot_date, start_time, end_time,
   booking_capacity, reserved_count, version, status)
VALUES
  (1, DATE_ADD(CURDATE(), INTERVAL 1 DAY),
   '09:00:00', '10:00:00', 1, 0, 0, 'AVAILABLE');

SELECT slot_id, resource_id, slot_date, start_time, end_time, status
FROM resource_slot
WHERE resource_id = 1
  AND slot_date = DATE_ADD(CURDATE(), INTERVAL 1 DAY)
ORDER BY slot_id DESC
LIMIT 1;
"@

$sql | docker compose exec -T mysql mysql -uroot -p6666 resourceflow
```

重复执行会命中 `uk_resource_slot_time`，重跑时换个起止时间或先删掉该时段。该 SQL 只重置时段库存，不清理已有预约。

装了 MySQL 客户端也可直连映射端口：

```powershell
mysql -h127.0.0.1 -P3306 -uroot -p6666 resourceflow -e "SELECT slot_id, slot_date, status FROM resource_slot ORDER BY slot_id DESC LIMIT 5;"
```

### 7.3 查询时段、创建预约、验证幂等

```powershell
$date = (Get-Date).AddDays(1).ToString("yyyy-MM-dd")
$slots = Invoke-RestMethod "http://localhost:8080/api/resources/1/slots?date=$date"
$slotId = $slots.data.slots[0].slotId

$requestId = "req-smoke-" + (Get-Date -Format "yyyyMMddHHmmss")
$body = @{
  resourceId = 1
  slotId     = $slotId
  requestId  = $requestId
  remark     = "本机冒烟"
} | ConvertTo-Json

$reservation = Invoke-RestMethod -Method Post `
  -Uri "http://localhost:8080/api/reservations" `
  -Headers $headers `
  -ContentType "application/json" `
  -Body $body

# 同一个 requestId 再提交一次，应拿到同一个 reservationId
$again = Invoke-RestMethod -Method Post `
  -Uri "http://localhost:8080/api/reservations" `
  -Headers $headers `
  -ContentType "application/json" `
  -Body $body

$again.data.reservationId -eq $reservation.data.reservationId   # True
```

预期 `status=CONFIRMED`，数据库只落一行。时段查询接口不需要 token。

### 7.4 查询与取消

```powershell
# 我的预约
Invoke-RestMethod "http://localhost:8080/api/reservations/my?page=1&pageSize=10" -Headers $headers | Select-Object -ExpandProperty data

# 预约详情
Invoke-RestMethod "http://localhost:8080/api/reservations/$($reservation.data.reservationId)" -Headers $headers

# 取消：POST，无请求体
Invoke-RestMethod -Method Post `
  -Uri "http://localhost:8080/api/reservations/$($reservation.data.reservationId)" `
  -Headers $headers
```

取消后状态 `CANCELLED`，`reserved_count` 回补 1，并在同一事务内尝试递补候补。

### 7.5 候补

```powershell
$wlBody = @{
  slotId    = $slotId
  requestId = "req-wl-smoke-" + (Get-Date -Format "yyyyMMddHHmmss")
} | ConvertTo-Json

# 加入候补
$wl = Invoke-RestMethod -Method Post `
  -Uri "http://localhost:8080/api/waitlists" `
  -Headers $headers `
  -ContentType "application/json" `
  -Body $wlBody

# 我的候补 / 详情
Invoke-RestMethod "http://localhost:8080/api/waitlists/me?page=1&pageSize=10" -Headers $headers
Invoke-RestMethod "http://localhost:8080/api/waitlists/$($wl.data.waitlistId)" -Headers $headers

# 取消候补：PATCH，无请求体
Invoke-RestMethod -Method Patch `
  -Uri "http://localhost:8080/api/waitlists/$($wl.data.waitlistId)/cancel" `
  -Headers $headers
```

加入候补要求研修室处于启用状态、时段尚未开始且确实已经约满，同时不能重复候补或已有该时段的活跃预约。相同 `requestId` 重试会返回原候补记录；若该请求号已用于其他时段，则返回幂等冲突。

### 7.6 管理员接口

```powershell
$adminLogin = Invoke-RestMethod -Method Post `
  -Uri "http://localhost:8080/api/auth/login" `
  -ContentType "application/json" `
  -Body '{"username":"admin","password":"123456"}'

$adminHeaders = @{ Authorization = "Bearer $($adminLogin.data.token)" }

# 用户详情
Invoke-RestMethod "http://localhost:8080/api/admin/users/2" -Headers $adminHeaders

# 修改用户状态：1=启用，0=禁用
Invoke-RestMethod -Method Patch `
  -Uri "http://localhost:8080/api/admin/users/2/status?status=1" `
  -Headers $adminHeaders
```

> `GET /api/admin/users` 用 `@RequestBody` 接收查询条件，属于非常规的 GET + body，`Invoke-RestMethod` 容易受限；建议用 `curl.exe` 或直接调详情接口。

### 7.7 常见业务错误

| 现象 | 原因 |
|---|---|
| `不能预约已开始的时间段` | 时段日期或开始时间已过，需插入未来时段 |
| `409 RESERVATION_3003` | 该时段名额已满 |
| `409 RESERVATION_3005` | 同一用户当天已有时间重叠的活跃预约 |
| `409 AUTH_1003` | 注册用户名已存在 |
| `401 COMMON_0002` | 未带 token、token 过期或格式不是 `Bearer <token>` |
| `403 COMMON_0003` | 普通用户访问 `/api/admin/**` |
| `403 AUTH_1002` | 账号被禁用（如 `zhoumin`） |

完整错误码见 [api.md](api.md) 第十一节。

## 八、自动化测试

### 8.1 测试分类

| 测试类 | 类型 | 依赖 |
|---|---|---|
| `AuthServiceImplTest`、`CategoryServiceImplTest`、`ResourceServiceImplTest`、`UserServiceImplTest`、`WaitlistServiceImplTest`、`ReservationServiceImplTest` | Mockito 单元测试 | 无 |
| `JwtUtilsTest`、`GlobalExceptionHandlerTest`、`SecurityConfigTest` | 纯单元测试 | 无 |
| `ReservationGuardTest` | Mockito 单元测试 | 无真实 Redis |
| `LuaScriptSmokeTest` | `@SpringBootTest` | 真实 Redis（db 2） |
| `ReservationConcurrencyTest` | `@SpringBootTest` | 真实 MySQL（`resourceflow_test`）+ Redis（db 2） |

### 8.2 常用命令

```powershell
# 只跑单元测试（不需要 MySQL / Redis）
mvn "-Dtest=!ReservationConcurrencyTest,!LuaScriptSmokeTest" test

# 全部测试（需要 resourceflow_test 与 Redis）
mvn test

# 并发测试
mvn -Dtest=ReservationConcurrencyTest test

# Redis Lua 冒烟（写入/删除 test:lua:verify）
mvn -Dtest=LuaScriptSmokeTest test

# 单个方法
mvn "-Dtest=ReservationConcurrencyTest#onlyOneSucceedsWithGateOn" test
```

### 8.3 并发测试说明

4 个 `@Test` + 1 个 `@RepeatedTest(5)`，共执行 9 次，覆盖：30 人抢 1 个名额（Redis 闸门开/关都只成功 1 个）、同一 `requestId` 并发 10 次只落 1 行、落库失败时 Redis 占位补偿释放、连续 5 轮每轮只成功 1 个。

警告：

- 每个用例执行前会依次 `DELETE FROM reservation / resource_slot / resource / user`，只应连 `resourceflow_test`；误指向开发库会清空开发数据。
- 要求 MySQL 严格模式（`sql_mode` 含 `STRICT`），否则超长 `remark` 会被静默截断，补偿用例失去意义。
- 不用 `@Transactional`、H2、mock Redis，必须连真实环境。

### 8.4 测试报告

Surefire 文本与 XML 报告位于 `target/surefire-reports/`。

## 九、JMeter 压测

### 9.1 脚本

> 以下 test1 / test2 为历史压测记录，造数时使用 `booking_capacity=10` 验证多名额扣减。当前业务边界已收敛为“单时段排他独占”，`booking_capacity` 固定为 `1`；新压测请按容量 1 造数并相应调整断言（1 个成功、其余按 `409 RESERVATION_3003` 拒绝）。历史报告保留原始口径，不复算。

| 文件 | 说明 |
|---|---|
| `src/test/jmeter/test1/create-reservation.jmx` | 30 线程并发创建预约，历史用于“30 人抢 10 个名额”的并发正确性测试 |
| `src/test/jmeter/test1/users.csv` | 30 个账号 `concurrent_u0` ~ `concurrent_u29`，密码 `123456` |
| `src/test/jmeter/test1/results/` | test1 的运行结果与 HTML 报告 |
| `src/test/jmeter/test2/test2.jmx` | 50 线程“创建 → 取消”闭环循环，用于 5 分钟稳定吞吐量测试 |
| `src/test/jmeter/test2/csv/token.csv` | 600 行 `resourceId,slotId,token`，60 个时段、每时段 10 个账号，JWT 2 小时有效 |
| `src/test/jmeter/test2/csv/user_credentials.csv` | 600 个测试账号 `username,password,resourceId,slotId`，密码 `123456` |
| `src/test/jmeter/test2/sql/slot.sql` | 60 个时段的造数 SQL |
| `src/test/jmeter/test2/sql/user_insert.sql` | 600 个测试用户数据 |
| `src/test/jmeter/test2/results/` | test2 的运行结果与 HTML 报告 |

**test1（并发正确性）**：30 线程、ramp-up 1 秒、循环 1 次、同步定时器 `groupSize=30`；登录取 token → 全部打 `resourceId=9001`、`slotId=9001` → 断言 `code=200` 且 `reservationId` 非空。

**test2（吞吐量）**：从 `token.csv` 取一行（`recycle=true`）→ `POST /api/reservations`（`requestId=${__UUID}`）→ 提取 `$.data.reservationId` → If 成立时 `POST /api/reservations/{id}` 取消。两个请求都断言 HTTP 200 + `code=200`，取消额外要求 `data.status=CANCELLED`。线程组 50 线程、ramp-up 10 秒、无限循环（`loops=-1`、`continue_forever=true`）、Duration 300 秒。

### 9.2 并发正确性测试数据（test1）

注册 30 个账号（已存在会 409，忽略）：

```powershell
0..29 | ForEach-Object {
  $u = "concurrent_u$_"
  try {
    Invoke-RestMethod -Method Post `
      -Uri "http://localhost:8080/api/auth/register" `
      -ContentType "application/json" `
      -Body (@{ username = $u; password = "123456" } | ConvertTo-Json) | Out-Null
    Write-Host "created $u"
  } catch {
    Write-Host "$u 已存在或创建失败：$($_.Exception.Message)"
  }
}
```

造 `slot_id=9001`（容量 10）：

```powershell
$sql = @"
DELETE FROM reservation WHERE slot_id = 9001;
DELETE FROM waitlist WHERE slot_id = 9001;
DELETE FROM resource_slot WHERE slot_id = 9001;
DELETE FROM resource WHERE resource_id = 9001;

INSERT INTO resource
  (resource_id, category_id, name, location, capacity, status)
VALUES
  (9001, 1, 'JMeter 压测室', '压测区', 10, 'ENABLED');

INSERT INTO resource_slot
  (slot_id, resource_id, slot_date, start_time, end_time,
   booking_capacity, reserved_count, version, status)
VALUES
  (9001, 9001, DATE_ADD(CURDATE(), INTERVAL 1 DAY),
   '09:00:00', '10:00:00', 10, 0, 0, 'AVAILABLE');
"@

$sql | docker compose exec -T mysql mysql -uroot -p6666 resourceflow
```

`test` profile 时把最后的库名换成 `resourceflow_test`——JMeter 打到应用，数据必须落在应用实际连的库。

> `ReservationConcurrencyTest` 也会创建同名账号，但密码是占位符 `x`，先跑过测试再注册会 409。处理：先删掉 `resourceflow_test.user` 里的 `concurrent_u%` 再注册，或直接改用 `dev` 库压测。

### 9.3 CSV 路径与 token 有效期

test1 的 `users.csv` 是相对路径，仓库搬家不用改；test2 的 `token.csv` 写的是绝对路径：

```text
C:/Users/22505/Desktop/resourceflow/src/test/jmeter/test2/csv/token.csv
```

换位置后改 JMX 的 `filename` 或 GUI 里的文件名。

`token.csv` 的 JWT 只有 2 小时。过期后用 `user_credentials.csv` 重新生成：

```powershell
$src = ".\src\test\jmeter\test2\csv\user_credentials.csv"
$dst = ".\src\test\jmeter\test2\csv\token.csv"
$rows = Import-Csv $src -Header username,password,resourceId,slotId
$out = New-Object System.Collections.Generic.List[string]
foreach ($r in $rows) {
  $body = @{ username = $r.username; password = $r.password } | ConvertTo-Json -Compress
  $resp = Invoke-RestMethod -Method Post -Uri "http://localhost:8080/api/auth/login" `
    -ContentType "application/json" -Body $body -TimeoutSec 10
  $out.Add("$($r.resourceId),$($r.slotId),$($resp.data.token)")
}
[System.IO.File]::WriteAllLines($dst, $out)
```

生成后 `(Import-Csv $dst -Header resourceId,slotId,token).Count` 应为 600。

### 9.4 执行

输出目录必须不存在或为空，每次换 `$run`：

```powershell
$run = "run-" + (Get-Date -Format "yyyyMMdd-HHmmss")
jmeter -n `
  -t .\src\test\jmeter\test1\create-reservation.jmx `
  -l ".\src\test\jmeter\test1\results\$run\results.jtl" `
  -e -o ".\src\test\jmeter\test1\results\$run\html-report"
```

`jmeter` 不在 PATH 时用绝对路径，例如 `& "D:\apache-jmeter-5.6.3\bin\jmeter.bat" -n -t ... -l ... -e -o ...`。

报告：`src/test/jmeter/test1/results/<run>/html-report/index.html`，仓库已有示例 `run-2026-11-12-01`。

### 9.5 并发正确性记录（历史：30 人抢 10 个名额）

定位是**验证不超卖**，不是吞吐测试。判据：成功数恰好等于名额、数据库不超卖、失败全部是预期的“名额已满”。

| 项 | 值 |
|---|---|
| 时间 | 2026-11-12 20:20:29.700 ~ 20:20:30.628（约 0.93 秒） |
| 环境 | Windows 11；Spring Boot 4.1.1（JDK 24.0.1）；MySQL 8.0.43 `resourceflow_test`；Redis 8.10.1 db 2；JMeter 5.6.3 |
| 配置 | 30 线程、ramp-up 1 秒、循环 1 次、同步定时器 `groupSize=30` |
| 数据 | `slot_id=9001`、`booking_capacity=10`、账号 `concurrent_u0` ~ `concurrent_u29` |

| 指标 | 数值 | 说明 |
|---|---|---|
| 总样本 | 60 | 30 登录 + 30 创建 |
| 创建成功 | 10 | HTTP 200，`CONFIRMED` |
| 预期拒绝 | 20 | HTTP 409，`RESERVATION_3003` |
| 非预期失败 | 0 | 无 5xx、无其他业务码 |
| JMeter errorCount / 错误率 | 20 / 33.33% | 409 也被计为 failed |
| 总吞吐 | 58.48 req/s | 报表 Total，仅 1 秒数据，不具吞吐意义 |
| 创建平均 / P90 / P95 / P99 | 49.93 / 94 / 95.8 / 98 ms | |
| 登录平均 | 108.90 ms | P90/P95/P99 = 129 ms |

数据库校验（`resourceflow_test`）：

```sql
SELECT slot_id, booking_capacity, reserved_count, status FROM resource_slot WHERE slot_id = 9001;
-- 9001 | 10 | 10 | FULL

SELECT status, COUNT(*) FROM reservation WHERE slot_id = 9001 GROUP BY status;
-- CONFIRMED | 10

SELECT COUNT(*) FROM waitlist WHERE slot_id = 9001;
-- 0
```

10 条 `CONFIRMED`、10 个不同用户、`active_key` 全部非空、无超卖、无重复落库。

结论：**30 人抢 10 个名额，10 个成功、20 个“名额已满”预期拒绝，`reserved_count=10`，并发正确性通过。**

报告：`src/test/jmeter/test1/results/run-2026-11-12-01/html-report/index.html`（原始数据为同目录 `results.jtl` 与 `statistics.json`）。

> `results/` 是未纳入 Git 跟踪的目录，链接只在本地有效。

### 9.6 吞吐量记录（test2，50 线程 / 5 分钟）

定位：50 个用户同时反复“创建 → 取消”时，预约链路能稳定跑多少 TPS、延迟和一致性是否可控。与 9.5 的区别是**持续 5 分钟、无限循环**，不是一次性并发。

采用闭环的原因：每轮结束名额已回补，同一批 `(用户, 时段)` 可无限复用，不需要几十万条唯一数据，也不会从第二轮开始大面积 409。代价是测到的是“创建+取消”的闭环吞吐，不是创建接口单独的上限。

| 项 | 值 |
|---|---|
| 时间 | 2026-11-14 01:39:11.477 ~ 01:44:11.412（299.94 秒） |
| 环境 | Windows 11（24 个处理器）；Spring Boot 4.1.1 / JDK 24.0.1；MySQL 8.0.43（Hikari 40）；Redis 8.10.1 db 2，闸门开启 |
| JMeter | 5.6.3，CLI，**JDK 21.0.9**，堆 1 GB |
| 配置 | 50 线程、ramp-up 10 秒、无限循环、Duration 300 秒 |
| 数据 | 600 账号、60 时段、`booking_capacity=10`、时段日期 2026-12-14 ~ 12-23 |

准备数据：

```sql
DELETE FROM reservation;
DELETE FROM waitlist;
UPDATE resource_slot
SET slot_date      = DATE_ADD(slot_date, INTERVAL 30 DAY),
    reserved_count = 0,
    status         = 'AVAILABLE',
    version        = 0;
```

```powershell
redis-cli -n 2 FLUSHDB
```

执行（注意先切 JDK，见 9.8）：

```powershell
$env:JAVA_HOME = "C:\Program Files\Java\jdk-21"
$env:PATH = "$env:JAVA_HOME\bin;$env:PATH"

$run = "stable-5min-" + (Get-Date -Format "HHmmss")
& "D:\apache-jmeter-5.6.3\bin\jmeter.bat" -n `
  -t .\src\test\jmeter\test2\test2.jmx `
  -l ".\src\test\jmeter\test2\results\$run\results.jtl" `
  -e -o ".\src\test\jmeter\test2\results\$run\html-report"
```

结果（`statistics.json`）：

| 事务 | 样本 | 错误 | 平均 | 中位数 | P90 | P95 | P99 | 最大 | Throughput |
|---|---|---|---|---|---|---|---|---|---|
| 用户预约（创建） | 166,997 | 0 | 53.11 ms | 46 ms | 58 ms | 63 ms | 74 ms | 2273 ms | **556.78 /s** |
| 取消预约 | 166,968 | 0 | 34.56 ms | 28 ms | 39 ms | 44 ms | 56 ms | 1917 ms | **558.37 /s** |
| Total（创建+取消） | 333,965 | 0 | 43.83 ms | 38 ms | 55 ms | 60 ms | 70 ms | 2273 ms | 1113.46 /s |

- **Total 是创建 + 取消两份样本，不能当 TPS**。一轮 = 一次创建 + 一次取消，两者样本数相等，所以“用户预约”行的吞吐就是轮次 TPS。
- 报表分位数由 `jmeter.reportgenerator.statistic_window`（默认 20000 样本的滑动窗口）估算，最后 2 万样本恰好都在稳定段，因而偏低。全量 333,965 条重算：创建 P90/P95/P99 = 64/77/**179** ms，P99.9 = 367 ms，>500 ms 共 113 条、>1 s 共 29 条；取消 P90/P95/P99 = 43/56/151 ms，P99.9 = 350 ms。Average / Median / Max 与报表一致。

稳态（剔除前 10 秒 ramp-up，窗口 289.94 秒）：创建 162,737 样本 → **561.29 TPS**，取消 162,748 → 561.33 TPS；每秒创建数中位数 620、P95 676、最高 704。

闭环核算：`561 × (53.11 + 34.56) ms ≈ 49.2`，与 50 线程吻合，说明线程几乎不空转——这是“50 个并发在线用户”的闭环吞吐，不是服务器理论上限。

全程 0 失败，但有两段抖动：

| 时间 | 现象 |
|---|---|
| t+30 ~ t+63 秒（约 33 秒） | 创建降到 150 ~ 260/s，平均响应升到 100 ~ 170 ms，之后自行恢复 |
| t+153 ~ t+156 秒（约 4 秒） | 创建仅 22 ~ 45/s，平均响应 600 ~ 875 ms，最大 2273 ms |

抖动期间 HTTP 与业务码仍全部 200，无失败样本。JMeter、应用、MySQL、Redis 同机抢 CPU 与磁盘，后端周期性刷盘就会形成这种凹口，也是全量 P99（179 ms）远高于 P95（77 ms）的原因。

跑完校验：

```sql
SELECT status, COUNT(*) FROM reservation GROUP BY status;
-- CONFIRMED 29 | CANCELLED 166968

SELECT SUM(reserved_count), MIN(reserved_count), MAX(reserved_count) FROM resource_slot;
-- 29 | 0 | 3

SELECT status, COUNT(*) FROM resource_slot GROUP BY status;
-- AVAILABLE 60

SELECT COUNT(*) FROM waitlist;
-- 0
```

- 预约总数与创建样本一致（166,997），取消数一致（166,968）；
- 29 条 `CONFIRMED` 是 300 秒到点瞬间在途、没走到取消的请求（占 0.017%），与 `SUM(reserved_count)=29` 一一对应，单时段最多 3，无超卖、无负数；
- Redis db2 剩 167,016 个键，全部带约 24 小时 TTL，是每次创建留下的幂等键。

结论：**50 线程 / 5 分钟，创建 556.78 TPS、取消 558.37 TPS（稳态约 561），0 失败；名额全部回补，无超卖、无重复落库。**

报告：`src/test/jmeter/test2/results/stable-5min-013824/html-report/index.html`（原始数据 `results.jtl` 333,965 行）。

与改造前对比（`src/test/jmeter/test2/results/run`，500 线程、ramp 10 秒、只循环 1 次）：

| 版本 | 线程 | 循环 | 时长 | 创建样本 | 创建 TPS | 平均响应 |
|---|---|---|---|---|---|---|
| 改造前 | 500 | 1 次 | 约 9.7 秒 | 500 | 51.43 /s | 22.19 ms |
| 本次 | 50 | 无限 | 299.94 秒 | 166,997 | 556.78 /s | 53.11 ms |

改造前的 51.43 req/s 约等于 `500 ÷ 10s`，是 ramp-up 的下发速度；平均响应从 22 ms 升到 53 ms，是 50 个线程真正同时在线后的正常排队。

### 9.7 结果判读口径

**并发正确性（test1）**

- 看成功数与失败原因，不要只看 Total 的 `errorPct`；N 抢 M 的预期结果是成功 M、拒绝 N−M（`409 RESERVATION_3003`）。
- 成功数 > 名额数、`reserved_count > booking_capacity`、或出现 5xx / 其他业务码才算失败。
- 断言要求 `code=200`，所以预期拒绝也会计入 failed；需要在报告里区分时，可在 JSR223 断言中把该组合标记为预期拒绝。

**吞吐量（test2）**

- 只看“用户预约”行的 `Transactions/s`，Total 是两倍样本。
- 剔除 ramp-up：`稳态 TPS ≈ 稳态样本数 ÷ (总时长 − ramp-up)`。本次 561.29 比整段 556.78 高约 0.8%。
- `Error %` 必须为 0。出现 `3003` 说明数据耗尽或上一轮没清空；出现 `3005` 说明同一用户未取消就发起下一次创建，属脚本顺序问题。
- P99 用 `results.jtl` 全量重算看，报表分位数受滑动窗口影响。
- 用 `TPS × (创建平均 + 取消平均) ≈ 线程数` 判断是否跑满；明显偏小说明线程空转或被限速。

### 9.8 注意事项

- test1 需要 30 个 `concurrent_u*` 可登录；test2 需要 600 个账号与未过期的 `token.csv`。
- 不要对开发库反复压测而不清理，`uk_reservations_active_key` 会阻止同一时段出现第二笔有效预约（`CONFIRMED` 时该键直接存 `slot_id`）。
- 观察 Redis 闸门效果保持 `resourceflow.reservation.redis.enabled=true`；压数据库兜底改为 `false` 后重启。
- 每次运行使用新的结果目录，JMeter 不覆盖非空目录。
- **JMeter 必须用 JDK 21**。JDK 24 下 Groovy 断言报 `Unsupported class file major version 68`，表现为 HTTP 200 但样本全部失败。
- `token.csv` 2 小时过期，跨天重跑先重新生成（见 9.3）。
- test2 跑完要清数据，否则下一轮大量 409：

  ```sql
  DELETE FROM reservation;
  DELETE FROM waitlist;
  UPDATE resource_slot SET reserved_count = 0, status = 'AVAILABLE', version = 0;
  ```

  ```powershell
  redis-cli -n 2 FLUSHDB
  ```

- 单机压测时 JMeter、应用、MySQL、Redis 共享资源，绝对 TPS 只适合同环境对比；要更平滑的曲线把 JMeter 放到另一台机器。

## 十、常见问题排查

| 现象 | 排查方向 |
|---|---|
| `Communications link failure` / `Connection refused` | MySQL 未启动，或 Compose 映射端口与应用配置不一致，见 3.2 |
| `Unknown database 'resourceflow_test'` | 未创建测试库，执行 4.1 |
| `Table 'resourceflow_test.user' doesn't exist` | 未对测试库执行 `../database/init/01-schema.sql` |
| `Access denied for user 'root'@...` | 密码不是 `6666`，或连错端口 / 实例 |
| `RedisConnectionFailureException` | Redis 未启动；或先关闭闸门 `resourceflow.reservation.redis.enabled=false` 再启动 |
| 启动时报 datasource 配置缺失 | profile 未激活，检查 `spring.profiles.active` 或启动参数 |
| `401 COMMON_0002` | 未带 `Authorization: Bearer <token>`，或 token 超过 2 小时 |
| `403 COMMON_0003` | 用了 USER 账号访问 `/api/admin/**` |
| `不能预约已开始的时间段` | 使用的是 2026-11-01 / 11-02 的种子时段，插入未来时段 |
| 注册返回 `409 AUTH_1003` | 用户名已存在；JMeter 账号重复创建时属正常 |
| 测试报 `MySQL 未开启严格模式` | 检查 `SELECT @@SESSION.sql_mode`，确保包含 `STRICT_TRANS_TABLES` |
| `mvn test` 在干净机器上失败 | 默认会跑两个 `@SpringBootTest`，需要 MySQL + Redis |
| Lombok 报 `cannot find symbol getXxx` | IDEA 未开启注解处理，或未安装 Lombok 插件 |
| 控制台中文乱码 | 执行 `chcp 65001`，并设置 `[Console]::OutputEncoding = [System.Text.Encoding]::UTF8` |
| 8080 被占用 | `netstat -ano | findstr :8080`，或启动时加 `--server.port=8081` |

## 十一、数据清理与重置

只清业务数据、保留账号和研修室：

```sql
DELETE FROM waitlist;
DELETE FROM reservation;
UPDATE resource_slot
SET reserved_count = 0,
    status = 'AVAILABLE',
    version = 0
WHERE status IN ('AVAILABLE', 'FULL');
```

先删 `waitlist` / `reservation` 再重置 `resource_slot`：DDL 没有外键，数据库不会替你检查顺序。

完全重置：

```powershell
docker compose down -v
docker compose up -d
# 然后重新执行第四章
```

## 十二、常用命令速查

```powershell
# 依赖
docker compose up -d
docker compose ps
docker compose logs -f mysql
docker compose down
docker compose down -v

# 建库建表
docker compose exec -T mysql mysql -uroot -p6666 -e "CREATE DATABASE IF NOT EXISTS resourceflow_test CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;"
Get-Content .\database\init\01-schema.sql -Raw | docker compose exec -T mysql mysql -uroot -p6666 resourceflow
Get-Content .\database\init\01-schema.sql -Raw | docker compose exec -T mysql mysql -uroot -p6666 resourceflow_test
Get-Content .\database\seed\02-seed.sql -Raw | docker compose exec -T mysql mysql -uroot -p6666 resourceflow

# 启动
mvn spring-boot:run "-Dspring-boot.run.profiles=dev"
mvn clean package -DskipTests
java -jar target/resourceflow-0.0.1-SNAPSHOT.jar --spring.profiles.active=dev

# 测试
mvn "-Dtest=!ReservationConcurrencyTest,!LuaScriptSmokeTest" test
mvn test
mvn -Dtest=ReservationConcurrencyTest test
mvn -Dtest=LuaScriptSmokeTest test

# JMeter
jmeter -n -t .\src\test\jmeter\test1\create-reservation.jmx -l .\src\test\jmeter\test1\results\run\results.jtl -e -o .\src\test\jmeter\test1\results\run\html-report
jmeter -n -t .\src\test\jmeter\test2\test2.jmx -l .\src\test\jmeter\test2\results\run\results.jtl -e -o .\src\test\jmeter\test2\results\run\html-report

# 数据库
docker compose exec -T mysql mysql -uroot -p6666 resourceflow
docker compose exec -T mysql mysql -uroot -p6666 -e "SHOW TABLES FROM resourceflow;"
```