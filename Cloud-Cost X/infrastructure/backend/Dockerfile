FROM eclipse-temurin:21-jdk AS build
WORKDIR /workspace
COPY backend/mvnw backend/mvnw.cmd backend/pom.xml ./
COPY backend/.mvn .mvn
RUN chmod +x mvnw && ./mvnw -B -q -DskipTests dependency:go-offline || true
COPY backend/src src
RUN ./mvnw -B -DskipTests package

FROM eclipse-temurin:21-jre
WORKDIR /app
RUN apt-get update && apt-get install -y --no-install-recommends curl && rm -rf /var/lib/apt/lists/*
RUN useradd -r -u 1001 cloudcostx
COPY --from=build /workspace/target/*.jar app.jar
USER cloudcostx
EXPOSE 8080
ENTRYPOINT ["java","-jar","/app/app.jar"]
