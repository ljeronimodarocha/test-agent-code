# Imagem do order-service (Fase 6 / Kubernetes).
# Build: docker build -t estudo/order:local order/  |  kind load docker-image estudo/order:local
FROM eclipse-temurin:21-jre
COPY target/*.jar /app/app.jar
EXPOSE 9093 8093
ENTRYPOINT ["java", "-jar", "/app/app.jar"]