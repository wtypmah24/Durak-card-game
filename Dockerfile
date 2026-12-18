# Stage 1: Build frontend + Spring Boot JAR
FROM maven:3.9.9-eclipse-temurin-21 AS builder

WORKDIR /workspace

COPY frontend ./frontend
COPY backend ./backend

WORKDIR /workspace/backend

RUN mvn -B clean package

# Stage 2: Production runtime
FROM debian:trixie-slim

WORKDIR /app

RUN apt-get update \
    && apt-get install -y --no-install-recommends \
       openjdk-21-jre-headless \
    && rm -rf /var/lib/apt/lists/*

COPY --from=builder /workspace/backend/target/durak.jar /app/durak.jar

ENV PORT=8080
ENV DURAK_BOT_DELAY_MS=650
ENV DURAK_ALLOWED_ORIGINS=*

EXPOSE 8080

ENTRYPOINT ["java", "-jar", "/app/durak.jar"]