FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /app

# Copiamos solo los archivos necesarios para aprovechar la cache de capas
COPY pom.xml ./
RUN mvn -q -e -DskipTests dependency:go-offline
COPY src ./src
RUN mvn -q -DskipTests package

FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=build /app/target/crawler-0.0.1-SNAPSHOT.jar /app/app.jar

ENV JAVA_OPTS=""
EXPOSE 8080
ENTRYPOINT ["sh","-c","java $JAVA_OPTS -jar /app/app.jar"]

