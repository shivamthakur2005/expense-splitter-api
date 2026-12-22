# Stage 1: build the jar with Maven and the full JDK
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build
COPY pom.xml .
RUN mvn -q -B dependency:go-offline
COPY src src
# Tests run in CI, where Testcontainers can reach Docker
RUN mvn -q -B package -DskipTests

# Stage 2: ship only the Java runtime and the jar
FROM eclipse-temurin:21-jre
WORKDIR /app
RUN useradd --system --no-create-home app
COPY --from=build /build/target/expense-splitter-api-*.jar app.jar
USER app
EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "app.jar"]
