# API Spring Boot in un container (CON-04): docker compose la costruisce e la avvia insieme al database,
# cosi' per provare il progetto non servono Java ne' Maven sul PC. Chi sviluppa l'API puo' sempre usare ./mvnw.

# 1. Compilazione con Maven. Le dipendenze restano in una cache di Docker tra una build e l'altra:
#    la prima volta scarica tutto (qualche minuto), poi ricompila solo il codice.
FROM maven:3.9.9-eclipse-temurin-21 AS build
WORKDIR /build
COPY pom.xml openapi.yaml ./
COPY src ./src
RUN --mount=type=cache,target=/root/.m2 mvn -B -q -Dmaven.test.skip=true package

# 2. Solo Java e il pacchetto dell'API: niente Maven, niente sorgenti.
FROM eclipse-temurin:21.0.5_11-jre
WORKDIR /app
COPY --from=build /build/target/arcade-api-*.jar arcade-api.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "arcade-api.jar"]
