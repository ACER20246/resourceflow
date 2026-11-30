# ResourceFlow

高并发资源预约与候补排队平台。

## 简介

面向研修室场景，解决瞬时抢约超卖、重复提交、取消后自动补位、候补公平排队等问题。

一致性由 MySQL 约束保证，Redis 只作为前置闸门承担拦截与削峰；Redis 不可用时自动降级放行，不影响最终正确性。详见 [数据库设计与并发控制](docs/er.md) 和 [本机开发与测试指南](docs/development.md)。

## 技术栈

已使用：

- Java 21 + Spring Boot 4.1.1
- Spring Security + JWT（jjwt 0.12.6）
- MySQL 8 + MyBatis-Plus 3.5.17
- Redis 8 + Spring Data Redis（Lua 原子占位，可开关）
- springdoc-openapi + Knife4j
- Docker Compose
- JMeter

规划中、尚未实现：

- RocketMQ / Redis Stream 事件通知
- Vue3 + Vite + Element Plus 前端
- Nginx 反向代理

## 核心功能

- 用户注册登录、JWT 鉴权、角色控制（USER / ADMIN）
- 研修室分类、研修室管理，时间段查询
- 高并发预约、取消、完成、签到
- 预约状态机：`CONFIRMED → CANCELLED / COMPLETED / EXPIRED`
- Redis Lua 原子预扣，前置拦截超卖
- `requestId` 幂等提交，防重复预约
- 同一用户同一天时间重叠校验
- 候补 FIFO 排队、取消后自动递补
- 定时任务：未签到超时失效、已结束预约自动完成
- 管理端用户查询、用户角色/状态管理、预约状态流转与代签到
- 统一响应结构与 `traceId` 链路标识
- JMeter 并发正确性测试（30 人抢 10 个名额，10 成功 + 20 个“名额已满”预期拒绝）与报告
- JMeter 吞吐量测试（50 线程“创建 → 取消”闭环 5 分钟，创建 556.78 TPS、0 失败）与报告

## 快速开始

### 环境要求

- JDK 21
- Maven 3.9+
- Docker / Docker Compose

### 1. 启动依赖

```bash
docker compose up -d
```

`compose.yaml` 将 MySQL 暴露在 **3307**、Redis 暴露在 **6379**。

> 注意：`application-dev.yml` 与 `application-test.yml` 都默认连接 `localhost:3306`，与 compose 的 3307 不一致。二选一：
> - 把 compose 的端口映射改为 `3306:3306`；
> - 或把两个配置文件中的 `resourceflow.datasource.port` 都改为 `3307`。

### 2. 初始化数据库

compose 没有挂载初始化 SQL，需要手动执行：

```powershell
Get-Content .\database\init\1.sql -Raw | docker compose exec -T mysql mysql -uroot -p6666 resourceflow
Get-Content .\database\seed\2.sql -Raw | docker compose exec -T mysql mysql -uroot -p6666 resourceflow
```

如果本机安装了 mysql 客户端，也可以直接连接容器映射端口（默认 3307；若按上面的方案 A 改为 3306，则用 3306）执行这两个文件。

### 3. 启动应用

```bash
mvn spring-boot:run "-Dspring-boot.run.profiles=dev"
```

> `application.yml` 当前默认激活 `test`，直接执行 `mvn spring-boot:run` 会连接 `resourceflow_test`。本机开发建议像上面这样显式使用 `dev`。

默认端口 `8080`：
- Swagger UI：http://localhost:8080/swagger-ui/index.html
- Knife4j：http://localhost:8080/doc.html

### 4. 验证

```powershell
curl.exe -X POST http://localhost:8080/api/auth/register `
  -H "Content-Type: application/json" `
  -d '{"username":"demo","password":"123456"}'
```

接口明细见 [docs/api.md](docs/api.md)。

## 配置项

| 配置 | 默认值 | 说明 |
|---|---|---|
| `resourceflow.reservation.redis.enabled` | `true` | Redis 闸门总开关，关闭后完全不访问 Redis |
| `resourceflow.reservation.redis.slot-ttl-seconds` | `300` | 时段占位 TTL（秒） |
| `resourceflow.reservation.redis.idempotent-ttl-seconds` | `86400` | 已完成幂等键 TTL（秒） |
| `resourceflow.reservation.redis.processing-ttl-seconds` | `60` | 处理中幂等键 TTL（秒） |
| `resourceflow.reservation.initial-status` | `CONFIRMED` | 预约初始状态，必须是占用名额的状态 |
| `resourceflow.reservation.check-in-grace-minutes` | `15` | 时段开始后的签到宽限（分钟） |

> `resourceflow.reservation.pending-timeout-minutes` 当前未被任何逻辑使用，状态机中也没有 `PENDING`，属于待清理配置。

## 测试

```bash
# 只跑单元测试，不需要 MySQL / Redis
mvn "-Dtest=!ReservationConcurrencyTest,!LuaScriptSmokeTest" test

# 全部测试，需要 resourceflow_test 与 Redis
mvn test
```

- 单元测试覆盖认证、分类、资源、预约、候补、JWT、异常处理等。
- `ReservationConcurrencyTest` 是真实 MySQL + Redis 的并发验收，会清空 `resourceflow_test` 的业务表，运行前需要：
  - 数据库 `resourceflow_test`，结构与 `database/init/1.sql` 一致；
  - `src/main/resources/application-test.yml` 指向本机 MySQL 3306、Redis db 2；
  - 运行：`mvn -Dtest=ReservationConcurrencyTest test`。
- JMeter 脚本与报告位于 `src/test/jmeter/`。
- 完整的建库、种子账号、手工冒烟和压测步骤见 [本机开发与测试指南](docs/development.md)。

## 项目结构

```text
src/main/java/com/github/acer20246/resourceflow
├── common/        # 通用响应、异常、枚举、JWT、Redis key、过滤器
├── config/        # Security、Redis、MyBatis-Plus、Swagger
├── controller/    # 用户端 REST 接口
│   └── admin/     # 管理端 REST 接口
├── dto/           # 请求参数
├── entity/        # 数据库实体
├── mapper/        # MyBatis-Plus Mapper
├── service/       # 业务接口、事务服务、Redis 闸门
├── task/          # 定时任务
└── vo/            # 响应视图

database/
├── init/1.sql     # 建表脚本
└── seed/2.sql     # 演示数据

docs/
├── api.md          # 接口文档
├── er.md           # ER 设计与并发控制
└── development.md  # 本机开发与测试指南
```

## 已知限制

- 当前为单机单体应用，所有业务写操作在同一个 MySQL 本地事务内完成，未引入 MQ 与 Outbox。
- 仓库不包含前端与 Nginx 配置。
- `operation_log` 表已在 DDL 中预留，但尚无对应写入代码。
- Redis 计数与数据库 `reserved_count` 是两套账，按设计允许漂移，由短 TTL 自愈；数据库始终是事实来源。
- 集成测试直连本机 MySQL / Redis，未使用 Testcontainers。

## License

见 [LICENSE](LICENSE)。
