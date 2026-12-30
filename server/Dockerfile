# ./gradlew build로 만든 실행 파일을 담는다.
FROM eclipse-temurin:25-jre

RUN useradd --system --no-create-home mytime
USER mytime
WORKDIR /app
COPY build/libs/mytime-server.jar .

EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=60", "-jar", "mytime-server.jar"]
