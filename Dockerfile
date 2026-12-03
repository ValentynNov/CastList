FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build
COPY pom.xml .
COPY backend backend
COPY frontend frontend
RUN mvn -q -DskipTests package
FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /build/target/castlist-1.0.jar app.jar
USER 10001
ENTRYPOINT ["java","-jar","app.jar"]
