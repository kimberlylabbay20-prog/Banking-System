FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml .
RUN mvn -B dependency:go-offline
COPY src ./src
RUN mvn -B -DskipTests package

FROM eclipse-temurin:21-jre
WORKDIR /app

# Non-root runtime user for safer container execution.
RUN useradd -r -u 10001 -g root appuser
COPY --from=build /app/target/k-bank-0.1.0-SNAPSHOT.jar /app/app.jar
RUN chown 10001:0 /app/app.jar

ENV SPRING_PROFILES_ACTIVE=prod
EXPOSE 8080
USER 10001

# Render provides PORT. Spring reads server.port=${PORT:8080} in prod profile.
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
