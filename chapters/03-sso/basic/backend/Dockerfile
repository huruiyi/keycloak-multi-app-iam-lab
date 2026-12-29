FROM maven:3.9.12-eclipse-temurin-21 AS build
WORKDIR /build
COPY pom.xml .
COPY src ./src
RUN --mount=type=cache,target=/root/.m2,sharing=locked mvn -B -ntp package

FROM eclipse-temurin:21-jre-jammy
WORKDIR /opt/demo
COPY --from=build /build/target/*.jar app.jar
USER 10001
ENTRYPOINT ["java", "-jar", "/opt/demo/app.jar"]
