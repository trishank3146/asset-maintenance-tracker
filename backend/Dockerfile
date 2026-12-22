# ---- build stage: compile and package the Spring Boot jar ----
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src ./src
RUN mvn -B -q package -DskipTests

# ---- run stage: small JRE image ----
FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /build/target/asset-maintenance-tracker-1.0.0.jar app.jar

# OpenShift runs containers as a random user id in group 0 (root group).
# Giving group 0 the same permissions as the owner makes the image work there too.
RUN chgrp -R 0 /app && chmod -R g=u /app
USER 1001

EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "/app/app.jar"]
