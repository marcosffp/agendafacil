# syntax=docker/dockerfile:1.7
# ---- Etapa 1: build com o Maven Wrapper (mesma ferramenta usada fora do Docker) ----
FROM eclipse-temurin:21.0.13_9-jdk-noble AS build
WORKDIR /src
COPY .mvn .mvn
COPY mvnw pom.xml ./
RUN --mount=type=cache,target=/root/.m2 ./mvnw -B -q dependency:go-offline || true
COPY src src
RUN --mount=type=cache,target=/root/.m2 ./mvnw -B -DskipTests package

# ---- Etapa 2: imagem de execução, só com o JRE ----
FROM eclipse-temurin:21.0.13_9-jre-noble
ENV TZ=America/Sao_Paulo
WORKDIR /app
RUN groupadd --system app && useradd --system --gid app --home /app app \
    && mkdir -p /app/data && chown -R app:app /app
COPY --from=build /src/target/agendafacil.jar /app/agendafacil.jar
USER app
# O banco H2 fica em /app/data (montado como volume no docker-compose).
VOLUME ["/app/data"]
EXPOSE 8080
HEALTHCHECK --interval=5s --timeout=3s --start-period=40s --retries=12 \
  CMD curl -fsS http://localhost:8080/services > /dev/null || exit 1
ENTRYPOINT ["java", "-jar", "/app/agendafacil.jar"]
