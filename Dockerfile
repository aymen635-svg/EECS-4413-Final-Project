# Smart Laundromat - application image
# Multi-stage build: compile with Maven + JDK, run on a small JRE image.

# ---------- build stage ----------
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /build

# Download dependencies first so they are cached until pom.xml changes
COPY pom.xml .
RUN mvn -q -B dependency:go-offline

COPY src ./src
# Tests run in CI / locally against a database; the image build only packages the app
RUN mvn -q -B -DskipTests package && cp target/*.jar app.jar

# ---------- runtime stage ----------
FROM eclipse-temurin:17-jre

# curl is used by the container healthcheck
RUN apt-get update \
    && apt-get install -y --no-install-recommends curl \
    && rm -rf /var/lib/apt/lists/*

# Run as an unprivileged user, not root
RUN useradd --system --create-home --uid 10001 laundromat
WORKDIR /app
COPY --from=build --chown=laundromat:laundromat /build/app.jar app.jar
USER laundromat

EXPOSE 8080

# Size the heap from the container's memory limit instead of the host's
ENV JAVA_OPTS="-XX:MaxRAMPercentage=75 -XX:+ExitOnOutOfMemoryError"

# Public endpoint that also exercises the database.
# Switch to the /health endpoint once the observability work adds it.
HEALTHCHECK --interval=15s --timeout=5s --start-period=60s --retries=5 \
    CMD curl -fsS http://localhost:8080/api/machines > /dev/null || exit 1

ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar"]
