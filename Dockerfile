# syntax=docker/dockerfile:1

# 1. Frontend: pnpm builds the Vite app into frontend/dist.
FROM node:26-slim AS frontend
# Node 25 and newer no longer bundle Corepack. Corepack then installs the pnpm version (and checks the hash) from
# the packageManager field of package.json.
RUN npm install --global corepack@0.36.0 && corepack enable
ENV COREPACK_ENABLE_DOWNLOAD_PROMPT=0
WORKDIR /build/frontend
COPY frontend/package.json frontend/pnpm-lock.yaml frontend/pnpm-workspace.yaml ./
RUN --mount=type=cache,id=pnpm-store,target=/pnpm/store \
    pnpm install --frozen-lockfile --store-dir /pnpm/store
COPY frontend/ ./
RUN pnpm build

# 2. Backend: Gradle builds the jar, with the frontend inside it as static resources.
FROM eclipse-temurin:25-jdk AS backend
WORKDIR /build/backend
COPY backend/ ./
COPY --from=frontend /build/frontend/dist/ src/main/resources/static/
RUN --mount=type=cache,id=gradle-home,target=/root/.gradle \
    ./gradlew bootJar --no-daemon

# 3. Runtime: only the JRE and the jar, run as a non-root user.
FROM eclipse-temurin:25-jre
RUN groupadd --system app && useradd --system --gid app --no-create-home --shell /usr/sbin/nologin app
WORKDIR /app
COPY --from=backend /build/backend/build/libs/app.jar app.jar
USER app
EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=60", "-jar", "/app/app.jar"]
