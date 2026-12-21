# ResourceFlow

高并发研修室预约与候补排队平台（前后端分离 + Docker Compose 一键部署）。

## 简介

面向高校研修室/会议室预约场景，解决高并发抢约超卖、重复提交、取消后自动补位与候补公平排队等问题。

系统以 **MySQL 唯一约束与条件更新** 作为数据一致性的最终保障，以 **Redis Lua 脚本** 作为高并发前置闸门承担抢占拦截与削峰；当 Redis 不可用时自动降级放行至数据库兜底校验，不影响最终业务正确性。

---

## 核心功能

### 用户端
- 用户注册与登录，基于 JWT 的无状态认证与令牌版本校验
- 研修室分类、研修室及可预约时段浏览
- 高并发预约、主动签到、完成使用、取消预约
- 时段满员后加入候补队列，按 FIFO 序号排队并在原预约取消时自动递补

### 管理端
- 用户管理：分页查询、角色切换（`USER` / `ADMIN`）、账号启用与禁用
- 分类、研修室及预约时段管理（支持批量生成时段与状态控制）
- 预约管理：分页检索、按状态机流转状态、管理员取消与代签到
- 候补队列查询与状态监控

### 并发与可靠性设计
- **单时段排他独占**：通过 `reservation.active_key` 仅在 `CONFIRMED` 时写入 `slot_id`，在物理层由唯一索引杜绝同一时段的第二笔有效预约
- **Redis 前置闸门 + Lua 原子准入/释放**：一次 Lua 脚本完成幂等判定、已满拦截与短期抢占，释放时按 owner 校验；Redis 故障时自动降级为数据库兜底
- **幂等与防重**：基于 `requestId` 实现预约与候补接口幂等；校验同一用户同时段重叠冲突；登录接口支持按 IP 与用户名限流
- **Outbox 事务消息与站内通知**：候补递补与超时过期同事务写入 `outbox_event`，由 `OutboxRelayTask`（每 3 秒）异步幂等投递至 `user_notification`
- **异步审计隔离**：通过 `@AuditLog` 切面与有界线程池 `auditExecutor` 异步写入 `operation_log`，峰值拒绝不反压核心预约链路
- **状态机与定时收敛**：统一的状态流转校验，定时任务自动清理超时未签到与已结束的预约及过期候补
- **可观测性**：统一接口响应包装与全链路 `traceId` 日志追踪，集成 Spring Boot Actuator 健康检查

### 压测核心结论（单机 HikariCP=20）
- **满员冲刷（30 并发 × 60s）**：开启 Redis Lua 闸门后 QPS **333 → 2,741（8.23×）**、P95 **135ms → 17ms（↓87.4%）**、P99 **185ms → 30ms（↓83.8%）**，0 个 5xx
- **瞬时抢约（30 并发屏障）**：P95 **1625ms → 79ms（↓95.1%）**，0 超卖、0 个 5xx；Redis 宕机态仍保证 **0 超卖、0 个 5xx**
- **稳态闭环（50 并发 × 5min）**：创建 **497.8 TPS** + 取消 **497.8 TPS** ≈ **995.6 写 TPS**（`confirmed_cnt == reserved_sum`）；已通过 `SHOW ENGINE INNODB STATUS` 定位 `0.001%` 死锁根因
- **候补递补 & Outbox**：20 并发取消 **20/20 成功**、`outbox_event` 20 条全 `SENT`、`user_notification` 20 条无 `"null"`

---

## 技术栈

| 层级 | 技术选型 |
|---|---|
| **后端** | Java 21、Spring Boot 4.1.1、Spring Security + JWT（jjwt 0.12.6）、MyBatis-Plus 3.5.17、Spring Data Redis、SpringDoc OpenAPI + Knife4j、Spring Boot Actuator |
| **前端** | Vue 3.5、TypeScript、Vite 8、Ant Design Vue 4、Vben Admin 5（`frontend/apps/web-antd`，pnpm 11.16 + Turborepo monorepo） |
| **基础设施与测试** | MySQL 8.0、Redis 7、Nginx（`stable-alpine` 静态托管与 `/api/` 反向代理）、Docker & Docker Compose、JMeter |

---

## 项目结构

```text
resourceflow/
├── compose.yaml                          # 全栈编排（mysql + redis + backend + frontend）
├── .env.example                          # 环境变量示例模板
├── backend/
│   ├── Dockerfile                        # Maven 3.9 + JDK 21 多阶段构建镜像
│   ├── pom.xml
│   ├── database/
│   │   ├── init/01-schema.sql            # 建表脚本
│   │   └── seed/02-seed.sql              # 演示与测试初始数据
│   ├── docs/                             # 接口文档、ER 与并发设计、开发指南
│   └── src/                              # Spring Boot 后端源码与测试（含 JMeter 脚本）
└── frontend/
    ├── Dockerfile                        # pnpm monorepo 多阶段构建 + Nginx 运行时镜像
    ├── nginx/
    │   └── default.conf.template         # Nginx 静态缓存、SPA 回退与 /api/ 反向代理模板
    ├── apps/
    │   ├── web-antd/                     # 主前端应用（@vben/web-antd）
    │   └── backend-mock/                 # 本地 Mock 服务
    ├── packages/                         # monorepo 共享业务与 UI 包
    └── internal/                         # 构建、TS、Lint 与 Tailwind 内部配置包
```

---

## 快速开始：Docker Compose 一键部署（推荐）

### 环境要求
- Docker 与 Docker Compose（支持 Compose v2 / BuildKit）
- 本机 `80` 端口未被占用（若冲突，可修改 [compose.yaml](compose.yaml) 中 `frontend.ports` 映射，例如改为 `"8088:80"`）

### 1. 配置环境变量

若根目录尚无 `.env` 文件，先从模板复制：

```bash
cp .env.example .env
```

环境变量说明（见 [.env.example](.env.example)）：

| 变量名 | 说明 | 备注 |
|---|---|---|
| `DB_NAME` | 数据库名称 | 默认 `resourceflow` |
| `DB_USERNAME` | 数据库用户名 | 当前 [compose.yaml](compose.yaml) 仅初始化 root 密码，保持 `root`（如需普通用户需在 `mysql` 服务补充 `MYSQL_USER`） |
| `DB_PASSWORD` | 数据库密码 | 生产环境请替换为强密码 |
| `JWT_SECRET_KEY` | JWT 签名密钥 | 生产环境请替换为至少 32 字节的随机密钥 |
| `SPRINGDOC_ENABLED` | 是否开启 Swagger / Knife4j | 生产默认 `false` |

### 2. 一键构建并启动

```bash
docker compose up -d --build
```

### 3. 检查服务状态与日志

```bash
docker compose ps
docker compose logs -f backend
```

等待 `mysql`、`redis`、`backend` 状态均变为 `healthy` 且 `frontend` 为 `Up`，即表示部署完成。

### 4. 访问系统与测试账号

- 前端页面：`http://localhost`（Nginx 监听 80 端口，并自动将 `/api/` 转发至后端 `http://backend:8080`）
- 首次启动会自动导入 [01-schema.sql](backend/database/init/01-schema.sql) 与 [02-seed.sql](backend/database/seed/02-seed.sql)，内置演示账号（密码均为 `123456`）：
  - **管理员**：`admin` / `123456`
  - **普通用户**：`lisi` / `123456`

### 5. 常用运维命令

```bash
# 仅重新构建并启动后端或前端
docker compose up -d --build backend
docker compose up -d --build frontend

# 停止并移除容器（保留 MySQL 与 Redis 数据卷）
docker compose down

# 清空数据卷并重新执行初始化 SQL（注意：init SQL 仅在 mysql_data 卷为空时执行）
docker compose down -v
docker compose up -d --build
```

---

## 本地开发运行（热更新调试）

### 环境要求
- JDK 21、Maven 3.9+
- Node.js 22+（支持 `^22.18.0 || ^24.12.0`）、pnpm 11+
- 本机可访问的 MySQL 8.0（默认 `localhost:3306`）与 Redis（默认 `localhost:6379`）
  > 注：根目录 [compose.yaml](compose.yaml) 默认将 MySQL 与 Redis 保留在容器内部网络，如需使用容器数据库供宿主机直连调试，可在 `compose.yaml` 中为 `mysql`/`redis` 补充 `ports` 映射。

### 1. 启动后端

```bash
cd backend
mvn spring-boot:run "-Dspring-boot.run.profiles=dev"
```

- 默认端口 `8080`（启动时请显式指定 `dev`，部署环境使用 `prod`）
- Swagger UI：`http://localhost:8080/swagger-ui/index.html`
- Knife4j：`http://localhost:8080/doc.html`

### 2. 启动前端

```bash
cd frontend
pnpm install
pnpm dev:antd
```

Vite 开发服务器会自动将 `/api` 请求代理到 `http://localhost:8080`。

---

## 核心配置项（后端）

| 配置 | 默认 / 说明 |
|---|---|
| `resourceflow.reservation.redis.enabled` | `true`（Redis 前置闸门总开关，关闭后直连 DB） |
| `resourceflow.reservation.redis.claim-ttl-seconds` | `10`（短期抢占锁 TTL，结束按 owner 释放） |
| `resourceflow.reservation.redis.full-ttl-seconds` | `300`（已满标记 TTL；生产按需可调回 `60`） |
| `resourceflow.rate-limit.enabled` | 登录防爆破限流开关（**生产上线前务必确保为 `true`**） |
| `resourceflow.scheduling.enabled` | 定时任务开关（跑并发单测时建议设为 `false`） |
| `spring.data.redis.timeout` | `500ms`（Redis 超时后触发 Fail-Open 降级） |

> 注：本机使用种子数据后可通过 `POST /api/admin/slots/generate`（管理员）一键补齐未来时段。

---

## 测试

```bash
cd backend

# 运行单元测试（不依赖 MySQL 与 Redis）
mvn "-Dtest=!ReservationConcurrencyTest,!LuaScriptSmokeTest,!PromotionOutboxIntegrationTest" test

# 运行全部测试（需要本机 resourceflow_test 库与 Redis db 2）
mvn test
```

完整并发单测明细、JMeter 压测数据、排障踩坑与死锁根因复盘见 [测试与压测报告](backend/docs/testing.md)。

---

## 更多文档

项目精简为 3 份核心文档：

- [接口文档](backend/docs/api.md) — REST 接口契约、错误码、VO 与定时任务
- [数据库设计与并发控制](backend/docs/er.md) — 9 张表 ER 图、约束索引、锁序与事务设计
- [测试与压测报告](backend/docs/testing.md) — 自动化测试、并发验收与 JMeter 压测证据

---

## License

见 [backend/LICENSE](backend/LICENSE)。
