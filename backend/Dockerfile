FROM maven:3.9.9-eclipse-temurin-21 AS build
WORKDIR /workspace
COPY pom.xml .
RUN mvn -q -DskipTests dependency:go-offline
COPY src ./src
RUN mvn -q -DskipTests package
COPY src/healthcheck/Healthcheck.java /workspace/Healthcheck.java
RUN javac -d /workspace/healthcheck /workspace/Healthcheck.java

FROM eclipse-temurin:21-jre
WORKDIR /app
RUN useradd --system --uid 10001 cliniccare && mkdir -p /app/uploads && chown -R cliniccare:cliniccare /app
COPY --from=build /workspace/target/cliniccare-api-1.0.0.jar /app/app.jar
COPY --from=build /workspace/healthcheck/Healthcheck.class /app/Healthcheck.class
USER cliniccare
EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "/app/app.jar"]
