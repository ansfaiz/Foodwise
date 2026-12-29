# Multi-stage build for FoodWise Spring Boot backend (Render Docker Web Service)
FROM maven:3.9.9-eclipse-temurin-21-alpine AS build
WORKDIR /app

COPY maven-settings.xml ./
COPY pom.xml ./
COPY src src
RUN mvn -s /app/maven-settings.xml -B clean package -DskipTests

FROM eclipse-temurin:21-jre-alpine AS runtime
WORKDIR /app

RUN addgroup -S foodwise && adduser -S foodwise -G foodwise
COPY --from=build /app/target/*.jar app.jar
RUN chown foodwise:foodwise app.jar

USER foodwise

ENV PORT=8080
EXPOSE 8080

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
