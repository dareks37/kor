FROM gradle:8.5-jdk21 AS builder
WORKDIR /app
COPY settings.gradle.kts build.gradle.kts ./
RUN gradle dependencies --no-daemon --configuration runtimeClasspath 2>/dev/null || true
COPY src ./src
RUN gradle shadowJar --no-daemon -x test

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
COPY --from=builder /app/build/libs/tester-1.0.jar app.jar
VOLUME ["/results"]
ENTRYPOINT ["java", "-jar", "app.jar"]
CMD ["-async", "100", "-sync", "100", "-url", "http://request:8081", "-out", "/results/results.txt"]
