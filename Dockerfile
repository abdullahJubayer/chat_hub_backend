FROM amazoncorretto:21-alpine AS build

WORKDIR /workspace

COPY gradlew ./gradlew
COPY gradle ./gradle
COPY build.gradle.kts settings.gradle.kts gradle.properties ./
COPY src ./src

RUN chmod +x ./gradlew && ./gradlew --no-daemon installDist

FROM amazoncorretto:21-alpine AS runtime

WORKDIR /app

COPY --from=build /workspace/build/install/chat-backend/ /app/

EXPOSE 8080

ENV JAVA_OPTS=""

ENTRYPOINT ["/app/bin/chat-backend"]
