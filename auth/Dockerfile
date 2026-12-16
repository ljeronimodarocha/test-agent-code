# Imagem do auth-service (Fase 6 / Kubernetes).
# Usa o boot jar gerado por `mvn package` (spring-boot-maven-plugin no POM raiz).
# Build: docker build -t estudo/auth:local auth/  |  kind load docker-image estudo/auth:local
FROM eclipse-temurin:21-jre
COPY target/*.jar /app/app.jar
EXPOSE 9090 8090
ENTRYPOINT ["java", "-jar", "/app/app.jar"]