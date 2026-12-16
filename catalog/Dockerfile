# Imagem do catalog-service (Fase 6 / Kubernetes).
# Build: docker build -t estudo/catalog:local catalog/  |  kind load docker-image estudo/catalog:local
FROM eclipse-temurin:21-jre
COPY target/*.jar /app/app.jar
EXPOSE 9091 8091
ENTRYPOINT ["java", "-jar", "/app/app.jar"]