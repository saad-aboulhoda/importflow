FROM eclipse-temurin:21-jdk-jammy AS build
WORKDIR /workspace
COPY .mvn .mvn
COPY mvnw pom.xml ./
RUN chmod +x mvnw && ./mvnw -B dependency:go-offline
COPY src src
RUN ./mvnw -B -DskipTests package

FROM eclipse-temurin:21-jre-jammy
RUN apt-get update && apt-get install -y --no-install-recommends curl && rm -rf /var/lib/apt/lists/* \
    && groupadd --gid 10001 importflow && useradd --uid 10001 --gid importflow importflow \
    && mkdir -p /data/uploads && chown importflow:importflow /data/uploads
WORKDIR /app
COPY --from=build /workspace/target/importflow-0.1.0-SNAPSHOT.jar app.jar
USER importflow
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
