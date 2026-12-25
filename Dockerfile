# Multi-stage build: Maven + JDK 17 Alpine -> JRE 17 Alpine
FROM maven:3.9-eclipse-temurin-17-alpine AS builder
WORKDIR /build

COPY pom.xml .
RUN mvn -B -q dependency:go-offline

COPY src ./src
RUN mvn -B -DskipTests package

FROM eclipse-temurin:17-jre-alpine
WORKDIR /app

RUN apk add --no-cache tzdata && \
    mkdir -p /data

ENV TZ=Europe/Moscow
VOLUME ["/data"]

COPY --from=builder /build/target/*-spring-boot.jar /app/app.jar

ENTRYPOINT ["java", "-Duser.timezone=Europe/Moscow", "-Djava.security.egd=file:/dev/./urandom", "-Dhibernate.types.print.banner=false", "-jar", "/app/app.jar"]
