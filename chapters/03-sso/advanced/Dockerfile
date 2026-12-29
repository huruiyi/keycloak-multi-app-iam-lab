FROM maven:3.9.12-eclipse-temurin-21 AS build
WORKDIR /build
COPY pom.xml .
COPY backend ./backend
COPY frontend/styles ./frontend/styles
RUN --mount=type=cache,target=/root/.m2,sharing=locked mvn -B -ntp package

FROM eclipse-temurin:21-jre-jammy AS app-a
COPY --from=build /build/backend/app-a/target/app-a-1.0.0.jar /app.jar

FROM eclipse-temurin:21-jre-jammy AS app-b
COPY --from=build /build/backend/app-b/target/app-b-1.0.0.jar /app.jar
