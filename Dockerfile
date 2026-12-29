FROM eclipse-temurin:21-jdk-alpine AS build

WORKDIR /app

# Copy the build files first so Gradle dependencies can be cached between builds.
COPY gradlew settings.gradle build.gradle ./
COPY gradle ./gradle
RUN chmod +x gradlew && ./gradlew --no-daemon dependencies

COPY src ./src
RUN ./gradlew --no-daemon clean bootJar -x test \
    && mkdir -p /out \
    && install -D "$(find build/libs -maxdepth 1 -type f -name '*.jar' ! -name '*-plain.jar' -print -quit)" /out/app.jar

FROM eclipse-temurin:21-jre-alpine

WORKDIR /app
RUN addgroup -S app && adduser -S app -G app \
    && mkdir -p /app/uploads \
    && chown -R app:app /app

COPY --from=build --chown=app:app /out/app.jar /app/app.jar

USER app
EXPOSE 10000
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
