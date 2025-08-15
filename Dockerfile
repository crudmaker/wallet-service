FROM gradle:8.14.3-jdk17-alpine AS build

WORKDIR /app

COPY build.gradle.kts settings.gradle.kts gradlew ./
COPY gradle ./gradle
RUN chmod +x gradlew
RUN ./gradlew build --no-daemon --stacktrace -x test || true

COPY src ./src
RUN ./gradlew build --no-daemon --stacktrace -x test

FROM openjdk:17-jdk-slim

COPY --from=build /app/build/libs/*.jar /usr/local/lib/app.jar

EXPOSE 8080

ENTRYPOINT ["java", "-jar", "/usr/local/lib/app.jar"]