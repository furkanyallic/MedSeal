# Stage 1: Build Spring Boot fat JAR with Maven & JDK 21
FROM maven:3.9.9-eclipse-temurin-21-alpine AS builder
WORKDIR /build

COPY pom.xml .
RUN mvn -B dependency:go-offline

COPY src ./src
RUN mvn -B clean package

# Stage 2: Minimal JRE 21 runtime container (used for both 'api' and 'worker' profiles)
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app

RUN addgroup -S medseal && adduser -S medseal -G medseal
COPY --from=builder /build/target/medseal-backend-1.0.0.jar app.jar

USER medseal
EXPOSE 8080

ENTRYPOINT ["java", "-XX:+UseContainerSupport", "-XX:MaxRAMPercentage=75.0", "-jar", "app.jar"]
