# syntax=docker/dockerfile:1

# ==================== 1. 构建阶段 ====================
FROM node:22-slim AS builder

ENV PNPM_HOME="/pnpm" \
    PATH="/pnpm:$PATH" \
    NODE_OPTIONS="--max-old-space-size=8192" \
    TZ=Asia/Shanghai \
    CI=true

# 与 frontend/package.json 中的 packageManager 保持一致
RUN corepack enable && corepack prepare pnpm@11.16.0 --activate

WORKDIR /app

# 拷贝 monorepo 源码（依赖 .dockerignore 排除 node_modules/dist）
COPY . .

# 安装依赖并仅构建 web-antd 及其内部依赖包
RUN --mount=type=cache,id=pnpm,target=/pnpm/store \
    pnpm install --frozen-lockfile \
    && pnpm run build:antd

# ==================== 2. 运行阶段 ====================
FROM nginx:stable-alpine AS runtime

ENV TZ=Asia/Shanghai \
    BACKEND_UPSTREAM=http://backend:8080

# 使用官方 nginx 镜像内置的 templates 机制，启动时自动 envsubst 替换 ${BACKEND_UPSTREAM}
COPY nginx/default.conf.template /etc/nginx/templates/default.conf.template
COPY --from=builder /app/apps/web-antd/dist /usr/share/nginx/html

EXPOSE 80
