# ResourceFlow

高并发资源预约与候补排队平台。

## 简介

面向研修室场景，解决瞬时抢约超卖、重复提交、取消后自动补位、候补公平排队等问题。

一致性由 MySQL 约束保证，Redis 只作为前置闸门承担拦截与削峰；Redis 不可用时自动降级放行，不影响最终正确性。详见 [数据库设计与并发控制](docs/er.md)、[本机开发与测试指南](docs/development.md) 和 [项目级审查与修改报告](docs/project-review.md)。

## 技术栈

已使用：

- Java 21 + Spring Boot 4.1.1
- Spring Security + JWT（jjwt 0.12.6）
- MySQL 8 + MyBatis-Plus 3.5.17
- Redis 8 + Spring Data Redis（Lua 原子占位，可开关）
- springdoc-openapi + Knife4j
- Docker Compose（当前仅编排 MySQL 与 Redis）
- JMeter
- Vue3 + Vite + Ant Design Vue（前端位于同级 `frontend/apps/web-antd`）

规划中、尚未实现：

- RocketMQ / Redis Stream 事件通知
- Nginx 反向代理与完整前后端一键部署

## 核心功能

- 用户注册登录、JWT 鉴权、角色控制（USER / ADMIN）
- 研修室分类、研修室管理，时间段查询
- 高并发预约、取消、完成、签到
- 单时段排他独占：同一时段最多 1 笔有效预约
- 物理层防重：`reservation.active_key` 仅在 `CONFIRMED` 时存 `slot_id`，唯一索引直接杜绝同一时段的第二笔有效预约
- 预约状态机：`CONFIRMED → CANCELLED / COMPLETED / EXPIRED`
- Redis 短期排他抢占 + Lua owner 比较删除；数据库条件更新与唯一索引兜底防超卖
- `requestId` 幂等提交，防重复预约
- 同一用户同一天时间重叠校验
- 候补 FIFO 排队、取消后自动递补
- 定时任务：未签到超时失效、已结束预约自动完成
- 管理端用户查询、用户角色/状态管理、预约状态流转与代签到
- 统一响应结构与 `traceId` 链路标识
- JMeter 并发正确性测试（多人并发抢同一时段，验证单时段排他独占、恰好 1 人成功）与报告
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

`compose.yaml` 将 MySQL 暴露在 **3306**、Redis 暴露在 **6379**，与当前 dev/test 配置一致。该 Compose 仅用于本机依赖，不应直接使用其中的演示密码部署到公网。

### 2. 初始化数据库

compose 没有挂载初始化 SQL，需要手动执行：

```powershell
Get-Content .\database\init\01-schema.sql -Raw | docker compose exec -T mysql mysql -uroot -p6666 resourceflow
Get-Content .\database\seed\02-seed.sql -Raw | docker compose exec -T mysql mysql -uroot -p6666 resourceflow
```

如果本机安装了 MySQL 客户端，也可以直接连接容器映射端口（当前默认 3306）执行这两个文件。

### 3. 启动应用

```bash
mvn spring-boot:run "-Dspring-boot.run.profiles=dev"
```

> 默认激活 `prod`，本机开发必须像上面这样显式使用 `dev`。生产启动前至少设置 `JWT_SECRET_KEY`（不少于 32 字节且不得使用历史默认密钥）、`DB_USERNAME`、`DB_PASSWORD`；可按需设置 `DB_HOST`、`DB_PORT`、`DB_NAME`、`REDIS_HOST`、`REDIS_PORT`、`REDIS_DATABASE`。生产默认关闭 Springdoc 接口文档。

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
| `resourceflow.reservation.redis.claim-ttl-seconds` | `10` | 同时段短期抢占锁 TTL（秒），操作结束会按 owner 主动释放 |
| `resourceflow.reservation.redis.full-ttl-seconds` | `300` | 时段已满标记 TTL（秒）；命中后仍回源数据库，不能作为最终拒绝依据 |
| `resourceflow.reservation.redis.idempotent-ttl-seconds` | `86400` | 已完成幂等键 TTL（秒） |
| `resourceflow.reservation.redis.processing-ttl-seconds` | `60` | 处理中幂等键 TTL（秒） |
| `resourceflow.scheduling.enabled` | `true` | 定时任务开关；test profile 默认关闭，避免后台任务干扰集成测试 |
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
  - 数据库 `resourceflow_test`，结构与 `database/init/01-schema.sql` 一致；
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
├── init/01-schema.sql     # 建表脚本
└── seed/02-seed.sql     # 演示数据

docs/
├── api.md          # 接口文档
├── er.md           # ER 设计与并发控制
└── development.md  # 本机开发与测试指南
```

## 已知限制

- 当前为单机单体应用，同一数据库内的多步写操作使用 MySQL 本地事务，未引入 MQ 与 Outbox。
- 前端源码位于独立同级仓库/目录 `frontend`；本仓库不包含 Nginx，也没有完整前后端一键部署。
- `operation_log` 表已在 DDL 中预留，但尚无对应写入代码；管理操作审计仍需补齐。
- Redis 只保存短期抢占锁、已满提示标记和幂等状态；数据库始终是事实来源。已满标记命中后会回源确认，取消后删除失败不会造成持续误拒。
- 集成测试直连本机 MySQL / Redis，未使用 Testcontainers；test profile 使用独立 `resourceflow_test` 和 Redis db 2，并关闭定时任务。

## License

见 [LICENSE](LICENSE)。
