# syntax=docker/dockerfile:1

# ==================== 1. 构建阶段 ====================
FROM maven:3.9.9-eclipse-temurin-21-alpine AS builder
WORKDIR /build

# 先只拷贝 pom.xml 利用层缓存（配合 BuildKit 缓存 .m2）
COPY pom.xml .
RUN --mount=type=cache,target=/root/.m2 \
    mvn dependency:go-offline -B

# 拷贝源码并打包
COPY src ./src
RUN --mount=type=cache,target=/root/.m2 \
    mvn clean package -DskipTests -B

# ==================== 2. 运行阶段 ====================
FROM eclipse-temurin:21-jre-alpine AS runtime

# 设置中国时区（与 application.yml 的 serverTimezone=Asia/Shanghai 一致）
RUN apk add --no-cache tzdata curl \
    && cp /usr/share/zoneinfo/Asia/Shanghai /etc/localtime \
    && echo "Asia/Shanghai" > /etc/timezone \
    && addgroup -S app && adduser -S app -G app

WORKDIR /app
COPY --from=builder --chown=app:app /build/target/*.jar app.jar

USER app

ENV TZ=Asia/Shanghai \
    SPRING_PROFILES_ACTIVE=prod \
    JAVA_OPTS="-XX:+UseContainerSupport -XX:MaxRAMPercentage=75.0"

EXPOSE 8080

# 已引入 spring-boot-starter-actuator，可直接做健康检查
HEALTHCHECK --interval=30s --timeout=5s --start-period=40s --retries=3 \
  CMD curl -fsS http://localhost:8080/actuator/health || exit 1

ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar"]