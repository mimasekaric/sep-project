# syntax=docker/dockerfile:1
#
# Generic image for every Spring Boot module of the monorepo.
# Build context = repo root, e.g.:
#   docker build -f infra/docker/spring.Dockerfile --build-arg MODULE=psp/transaction-service .
#
# Certificates and secrets are NOT baked into the image: they are mounted / passed at runtime.

FROM maven:3.9-eclipse-temurin-23 AS build
ARG MODULE
WORKDIR /workspace

# Parent POM + module POM first so that dependencies are cached between source changes
COPY pom.xml ./
COPY ${MODULE}/pom.xml ${MODULE}/
RUN --mount=type=cache,target=/root/.m2,sharing=locked \
    mvn -B -q -f ${MODULE}/pom.xml dependency:go-offline

COPY ${MODULE}/src ${MODULE}/src
RUN --mount=type=cache,target=/root/.m2,sharing=locked \
    mvn -B -q -f ${MODULE}/pom.xml package -DskipTests \
 && cp ${MODULE}/target/*.jar /workspace/app.jar

FROM eclipse-temurin:23-jre-alpine
RUN addgroup -S app && adduser -S -G app app
WORKDIR /app
COPY --from=build /workspace/app.jar app.jar
# Never run as root (PCI DSS 7 - least privilege)
USER app
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
