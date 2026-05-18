FROM gradle:8.5-jdk21 AS builder
WORKDIR /app
COPY settings.gradle.kts build.gradle.kts ./
RUN gradle dependencies --no-daemon --configuration runtimeClasspath 2>/dev/null || true
COPY src ./src
RUN gradle shadowJar --no-daemon -x test

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
COPY --from=builder /app/build/libs/response-1.0.jar app.jar
EXPOSE 8080
CMD ["java", "-jar", "app.jar"]
