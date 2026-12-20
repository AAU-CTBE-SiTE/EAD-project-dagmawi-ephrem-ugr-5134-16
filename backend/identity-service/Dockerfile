FROM maven:3.9.9-eclipse-temurin-21-alpine AS build
WORKDIR /app
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src ./src
RUN mvn -B -DskipTests package

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
RUN addgroup -S jambridge && adduser -S jambridge -G jambridge
COPY --from=build /app/target/*.jar app.jar
USER jambridge
EXPOSE 8081
ENTRYPOINT ["java", "-jar", "app.jar"]
