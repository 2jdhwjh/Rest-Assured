# ============================================================
# AI测试平台 - Dockerfile
# 多阶段构建：构建阶段 + 运行阶段
# ============================================================

# ----------- 构建阶段 -----------
FROM maven:3.9.6-eclipse-temurin-17 AS builder

WORKDIR /app
COPY pom.xml .
RUN mvn dependency:go-offline -B

COPY src ./src
RUN mvn clean package -DskipTests -B

# ----------- 运行阶段 -----------
FROM eclipse-temurin:17-jre-alpine

LABEL maintainer="test-platform-team"
LABEL description="AI驱动的自动化测试平台"

WORKDIR /app

# 创建非root用户运行
RUN addgroup -g 1000 appgroup && \
    adduser -u 1000 -G appgroup -D appuser

# 创建日志目录
RUN mkdir -p /app/logs /app/reports && \
    chown -R appuser:appgroup /app

# 复制构建产物
COPY --from=builder /app/target/ai-test-platform.jar /app/ai-test-platform.jar
COPY src/main/resources/db/init.sql /app/db/init.sql

# 切换到非root用户
USER appuser

# JVM参数优化
ENV JAVA_OPTS="-Xms512m -Xmx1024m -XX:+UseG1GC -XX:MaxGCPauseMillis=200 \
-Djava.security.egd=file:/dev/./urandom"

EXPOSE 8080

HEALTHCHECK --interval=30s --timeout=10s --retries=3 \
    CMD wget --quiet --tries=1 --spider http://localhost:8080/actuator/health || exit 1

ENTRYPOINT ["sh", "-c", "java $JAVA_OPTS -jar /app/ai-test-platform.jar"]