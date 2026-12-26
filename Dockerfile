# Stage 1: Build
FROM debian:trixie-slim AS builder

WORKDIR /workspace

RUN apt-get update \
    && apt-get install -y --no-install-recommends \
       maven \
       openjdk-21-jdk \
    && rm -rf /var/lib/apt/lists/*

COPY pom.xml ./pom.xml
COPY durak-engine ./durak-engine
COPY frontend ./frontend
COPY backend ./backend

RUN mvn -B clean package -DskipTests

# Stage 2: Runtime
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
