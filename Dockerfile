FROM maven:3.9.9-eclipse-temurin-17 AS build
WORKDIR /workspace

ENV MAVEN_OPTS="-Dmaven.wagon.http.retryHandler.count=8 -Dmaven.wagon.httpconnectionManager.ttlSeconds=120 -Dhttp.keepAlive=false"

COPY pom.xml pom.xml
COPY backend-service/pom.xml backend-service/pom.xml
COPY frontend-service/pom.xml frontend-service/pom.xml
COPY credit-history-stub/pom.xml credit-history-stub/pom.xml

RUN --mount=type=cache,target=/root/.m2 mvn -B -ntp dependency:go-offline dependency:resolve-plugins

COPY backend-service/src backend-service/src
COPY frontend-service/src frontend-service/src
COPY credit-history-stub/src credit-history-stub/src

RUN --mount=type=cache,target=/root/.m2 mvn -B -ntp clean package -DskipTests

FROM eclipse-temurin:17-jre AS backend-service
WORKDIR /app
COPY --from=build /workspace/backend-service/target/backend-service-1.0.0-SNAPSHOT.jar app.jar
EXPOSE 8081
ENTRYPOINT ["java", "-jar", "/app/app.jar"]

FROM eclipse-temurin:17-jre AS frontend-service
WORKDIR /app
COPY --from=build /workspace/frontend-service/target/frontend-service-1.0.0-SNAPSHOT.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]

FROM eclipse-temurin:17-jre AS credit-history-stub
WORKDIR /app
COPY --from=build /workspace/credit-history-stub/target/credit-history-stub-1.0.0-SNAPSHOT.jar app.jar
EXPOSE 8082
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
