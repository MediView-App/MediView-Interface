# MediView 백엔드 (Spring Boot 4 / Java 21)
FROM eclipse-temurin:21-jdk AS build
WORKDIR /app
COPY . .
# gradlew 실행권한/CRLF 정규화 후 bootJar 만 빌드(테스트는 CI 에서 별도 수행)
RUN chmod +x gradlew && sed -i 's/\r$//' gradlew && ./gradlew bootJar -x test --no-daemon

FROM eclipse-temurin:21-jre
WORKDIR /app
# bootJar 만 생성되므로 build/libs 에 실행 가능 jar 하나만 존재
COPY --from=build /app/build/libs/*.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
