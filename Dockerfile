# syntax=docker/dockerfile:1.7
# ---------------------------------------------------------------------------
# One Dockerfile for every ShopFlow service (multi-stage build).
#   docker build --build-arg MODULE=order-service -t shopflow/order-service:1.0.0 .
# The build context is the project root so Maven can see the parent POM and
# the shared `common` module.
# ---------------------------------------------------------------------------

########## Stage 1: build the jar with Maven ##########
FROM maven:3.9-eclipse-temurin-21 AS build
ARG MODULE
WORKDIR /workspace
COPY . .
# BuildKit cache mount keeps ~/.m2 between builds, so dependencies are
# downloaded once instead of on every build. `-pl <module> -am` builds only
# the requested module plus the modules it depends on (common).
RUN --mount=type=cache,target=/root/.m2,sharing=locked \
    mvn -q -B -pl ${MODULE} -am -DskipTests package \
 && cp ${MODULE}/target/${MODULE}-*.jar /workspace/app.jar

########## Stage 2: small runtime image (JRE only, no Maven, no sources) ##########
FROM eclipse-temurin:21-jre
# curl is used by the container HEALTHCHECK defined in docker-compose.yml
RUN apt-get update \
 && apt-get install -y --no-install-recommends curl \
 && rm -rf /var/lib/apt/lists/*
# Run as an unprivileged user: a container escape then lands with no root rights.
# A NUMERIC uid lets Kubernetes verify `runAsNonRoot: true`.
RUN groupadd --system --gid 10001 app && useradd --system --uid 10001 --gid app --home /app app
WORKDIR /app
COPY --from=build --chown=10001:10001 /workspace/app.jar app.jar
USER 10001
# Size the heap from the container memory limit rather than the host RAM.
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75 -XX:+ExitOnOutOfMemoryError"
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
