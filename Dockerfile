# Multi-stage build for risk-app: Maven build -> slim JRE runtime with PropertiesLauncher.
FROM maven:3.9-eclipse-temurin-17 AS builder

WORKDIR /build

COPY . .

RUN mvn -B -DskipTests -pl risk-app -am package

FROM eclipse-temurin:17-jre AS runtime

WORKDIR /app

RUN groupadd --system --gid 1001 riskapp \
    && useradd --system --uid 1001 --gid riskapp --home-dir /app --shell /usr/sbin/nologin riskapp \
    && mkdir -p /app/ext \
    && chown -R riskapp:riskapp /app

COPY --from=builder --chown=riskapp:riskapp /build/risk-app/target/risk-app-*.jar /app/app.jar

USER riskapp

EXPOSE 8080

HEALTHCHECK --interval=30s --timeout=5s --start-period=60s --retries=5 \
    CMD curl -fsS http://127.0.0.1:8080/actuator/health || exit 1

# Spring Boot ZIP layout uses PropertiesLauncher so -Dloader.path=/app/ext loads external jars.
ENTRYPOINT ["java", "-Dloader.path=/app/ext", "-jar", "/app/app.jar"]
