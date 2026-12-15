FROM eclipse-temurin:21-jdk AS build
WORKDIR /build
COPY . .
RUN sed -i 's/\r$//' gradlew && sh gradlew --no-daemon --max-workers=2 bootJar
FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /build/build/libs/*.jar /app/obra.jar
USER 10001
ENV SPRING_PROFILES_ACTIVE=prod
ENTRYPOINT ["java","-XX:MaxRAMPercentage=62.0","-jar","/app/obra.jar"]
