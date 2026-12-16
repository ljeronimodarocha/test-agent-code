# Imagem do notification-service (Fase 6 / Kubernetes).
# Build: docker build -t estudo/notification:local notification/  |  kind load docker-image estudo/notification:local
FROM eclipse-temurin:21-jre
COPY target/*.jar /app/app.jar
EXPOSE 9095 8095
ENTRYPOINT ["java", "-jar", "/app/app.jar"]