# Imagem do payment-service (Fase 6 / Kubernetes).
# Build: docker build -t estudo/payment:local payment/  |  kind load docker-image estudo/payment:local
FROM eclipse-temurin:21-jre
COPY target/*.jar /app/app.jar
EXPOSE 9094 8094
ENTRYPOINT ["java", "-jar", "/app/app.jar"]