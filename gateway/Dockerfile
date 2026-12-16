# Imagem do gateway (Fase 6 / Kubernetes). Nao tem servidor gRPC (e cliente);
# expoe apenas o HTTP de entrada (8088).
# Build: docker build -t estudo/gateway:local gateway/  |  kind load docker-image estudo/gateway:local
FROM eclipse-temurin:21-jre
COPY target/*.jar /app/app.jar
EXPOSE 8088
ENTRYPOINT ["java", "-jar", "/app/app.jar"]