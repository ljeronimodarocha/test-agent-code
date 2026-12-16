# Imagem do cart-service (Fase 6 / Kubernetes).
# Build: docker build -t estudo/cart:local cart/  |  kind load docker-image estudo/cart:local
FROM eclipse-temurin:21-jre
COPY target/*.jar /app/app.jar
EXPOSE 9092 8092
ENTRYPOINT ["java", "-jar", "/app/app.jar"]