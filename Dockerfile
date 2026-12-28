FROM eclipse-temurin:25-jdk AS build
WORKDIR /build
COPY .mvn .mvn
COPY mvnw pom.xml ./
COPY docs/api/openapi.yaml docs/api/
COPY src/main src/main
RUN ./mvnw -B -Dmaven.test.skip=true package

FROM eclipse-temurin:25-jre
WORKDIR /app
RUN mkdir -p /data/sqlite /data/evidence && chown -R 10001:10001 /app /data && chmod 700 /data/*
COPY --from=build /build/target/*.jar app.jar
# Private testing default. Override SPRING_PROFILES_ACTIVE for real sellers.
ENV SPRING_PROFILES_ACTIVE=mobile-dev
USER 10001:10001
EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=70", "-jar", "app.jar"]
