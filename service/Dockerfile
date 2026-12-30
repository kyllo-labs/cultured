# syntax=docker/dockerfile:1
# Cultured service — gradle build → temurin JRE alpine, non-root.

FROM eclipse-temurin:25-jdk-alpine AS build
WORKDIR /src
COPY gradlew ./
COPY gradle/wrapper gradle/wrapper
COPY build.gradle.kts settings.gradle.kts gradle.properties ./
COPY src src
# Cache deps between builds; wrapper jar is committed.
RUN --mount=type=cache,target=/root/.gradle chmod +x gradlew && ./gradlew --no-daemon clean installDist

FROM eclipse-temurin:25-jre-alpine
RUN addgroup -S app && adduser -S app -G app
WORKDIR /app
COPY --from=build /src/build/install/cultured-service /app
EXPOSE 8080
USER app
ENV PORT=8080
HEALTHCHECK --interval=30s --timeout=3s CMD wget -qO /dev/null http://127.0.0.1:8080/healthz || exit 1
ENTRYPOINT ["/app/bin/cultured-service"]
