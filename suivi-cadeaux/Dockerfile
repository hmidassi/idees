# syntax=docker/dockerfile:1
# Image OCI portable : aucune dépendance à un hébergeur, configuration 100 % par variables
# d'environnement, écoute sur $PORT (8080 par défaut).

FROM docker.io/library/maven:3.9-eclipse-temurin-21 AS build
WORKDIR /src
COPY pom.xml .
COPY frontend/package.json frontend/package-lock.json frontend/
RUN --mount=type=cache,target=/root/.m2 mvn -B -q dependency:go-offline -Dskip.frontend=true
COPY frontend frontend
COPY src src
RUN --mount=type=cache,target=/root/.m2 mvn -B -q package -DskipTests \
 && java -Djarmode=tools -jar target/suivi-cadeaux.jar extract --layers --launcher --destination /extrait

FROM docker.io/library/eclipse-temurin:21-jre
RUN useradd --system --uid 10001 --no-create-home app
WORKDIR /app
COPY --from=build /extrait/dependencies/ ./
COPY --from=build /extrait/spring-boot-loader/ ./
COPY --from=build /extrait/snapshot-dependencies/ ./
COPY --from=build /extrait/application/ ./
USER app
ENV PORT=8080
EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-XX:TieredStopAtLevel=1", "org.springframework.boot.loader.launch.JarLauncher"]
