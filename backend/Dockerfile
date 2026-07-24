FROM eclipse-temurin:21-jdk-jammy AS build

WORKDIR /workspace

COPY gradle ./gradle
COPY gradlew gradlew.bat build.gradle settings.gradle ./
COPY src ./src

RUN chmod +x gradlew \
    && ./gradlew bootJar -x test --no-daemon

FROM eclipse-temurin:21-jre-jammy AS runtime

RUN groupadd --system beautyshelf \
    && useradd --system --gid beautyshelf --home-dir /app --shell /usr/sbin/nologin beautyshelf

WORKDIR /app

COPY --from=build --chown=beautyshelf:beautyshelf \
    /workspace/build/libs/beautyshelf-backend-0.0.1-SNAPSHOT.jar \
    /app/beautyshelf.jar

USER beautyshelf

EXPOSE 8080

ENTRYPOINT ["java", "-jar", "/app/beautyshelf.jar"]
