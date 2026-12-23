# syntax=docker/dockerfile:1

# 1. build the React app
FROM node:22-alpine AS web
WORKDIR /app
COPY frontend/package.json frontend/package-lock.json ./
RUN npm ci
COPY frontend/ ./
RUN npm run build

# 2. build the jar, with the frontend served from classpath static/
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /src/backend
COPY backend/pom.xml ./
# only main: tests run in CI, not while building the image
COPY backend/src/main ./src/main
# the pom bundles the dataset from ../data
COPY data /src/data
COPY --from=web /app/dist ./src/main/resources/static
# the cache mount keeps downloaded jars between builds
RUN --mount=type=cache,target=/root/.m2 \
    mvn -B -q -DskipTests package && cp target/*.jar /app.jar

# 3. runtime: a JRE and the jar, nothing else
FROM eclipse-temurin:21-jre-alpine
RUN addgroup -S app && adduser -S -G app app
WORKDIR /app
COPY --from=build /app.jar app.jar
USER app

# The VM also runs Postgres and Caddy. Heap is 60% of the container limit, the rest is
# for metaspace and thread stacks. SerialGC has the smallest footprint and is enough
# for a small heap on 1-2 cores. Exit on OOM so the restart policy brings the app back.
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=60 -XX:+UseSerialGC -XX:+ExitOnOutOfMemoryError"

EXPOSE 8080
# wget is the busybox one that ships with alpine
HEALTHCHECK --interval=10s --timeout=3s --start-period=90s --retries=6 \
    CMD wget -q -O /dev/null http://127.0.0.1:8080/api/health || exit 1
ENTRYPOINT ["java", "-jar", "app.jar"]
