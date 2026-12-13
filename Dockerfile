# syntax=docker/dockerfile:1

# ---------------------------------------------------------------------------
# Stage 1 (build): JDK + Gradle wrapper, builds the executable Spring Boot jar.
# Nothing from this stage except the jar reaches the final image.
# ---------------------------------------------------------------------------
FROM eclipse-temurin:25-jdk AS build
WORKDIR /workspace

# The wrapper and the build scripts change rarely, so they go into their own layers:
# the Gradle distribution is downloaded once and reused until these files change.
COPY --chmod=755 gradlew ./
COPY settings.gradle.kts build.gradle.kts ./
COPY gradle gradle
RUN ./gradlew --no-daemon --version

# The sources change often. The cache mount keeps downloaded dependencies between builds.
COPY src src
RUN --mount=type=cache,target=/root/.gradle \
    ./gradlew --no-daemon bootJar -x test

# ---------------------------------------------------------------------------
# Stage 2 (runtime): JRE only. No sources, no Gradle, no JDK tools.
# ---------------------------------------------------------------------------
FROM eclipse-temurin:25-jre AS runtime

# The application does not need root: run it as a dedicated system user.
RUN groupadd --system app && useradd --system --gid app --home-dir /app --shell /usr/sbin/nologin app

WORKDIR /app
COPY --from=build --chown=app:app /workspace/build/libs/finance-manager-*.jar app.jar

# Wallets and users live in the data directory; mount a volume here to keep them.
# logs/ is created next to the working directory, so /app must stay writable for the user.
RUN mkdir -p /app/data && chown -R app:app /app
ENV FINMANAGER_DATA_DIR=/app/data
VOLUME /app/data

USER app
EXPOSE 8080

# Exec form: java is PID 1 and receives SIGTERM, so wallets are saved on `docker stop`.
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "app.jar"]
