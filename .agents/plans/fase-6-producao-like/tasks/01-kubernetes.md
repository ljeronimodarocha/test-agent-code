# Task 01 — Kubernetes

**Plano:** `.agents/plans/fase-6-producao-like/plano.md`
**Status:** concluída
**Dependências:** Fase 5

## Objetivo

Colocar os serviços em Kubernetes com deploy isolado por serviço.

## Passos

1. Escolher o runtime local (ex.: kind/minikube) e criar os manifests (Deployment + Service por serviço).
2. Definir ConfigMaps/Secrets para config e segredos (DB, broker, JWT).
3. Mapear os bancos/broker (Postgres por serviço, RabbitMQ) no cluster.
4. Aplicar os manifests e validar que cada serviço sobe e responde isoladamente.
5. Testar escala de um serviço (ex.: catalog) sem mexer nos outros.

## Critérios de aceitação

- [x] Serviços deployed no Kubernetes e respondendo.
- [x] Deploy isolado por serviço confirmado.
- [x] Escala de um serviço verificada isoladamente.

## Notas

- Runtime local: **kind** (kubectl v1.37.4 + kind v0.33.0 em `.tools/bin/`), cluster `estudo`, k8s v1.37.0.
- Imagens via **boot jar**: `spring-boot-maven-plugin` no POM raiz (herdado por todos os módulos) + Dockerfile `FROM eclipse-temurin:21-jre` + `COPY target/*.jar /app/app.jar` (7 Dockerfiles, um por módulo).
- Hosts gRPC parametrizados via `@Value("${grpc.service.<svc>.host:localhost}")` — gateway (5 canais), order (catalog+payment) e cart (catalog); default `localhost` (uso local), override por env no K8s (`GRPC_SERVICE_CATALOG_HOST=catalog` etc.).
- Manifestos em `k8s/`: `00-namespace.yaml` (ns `estudo`), `01-secret.yaml` (jwt-secret, db-user/pass, rabbitmq-user/pass), `10-infra.yaml` (rabbitmq:3-management, redis:7-alpine, 6× postgres:16 com emptyDir + POSTGRES_DB por serviço, ADR-004) e 1 arquivo por serviço (Deployment+Service) com env overrides (`SPRING_DATASOURCE_URL=jdbc:postgresql://postgres-<svc>:5432/<db>`, secretKeyRef para JWT/banco/broker), probes no `/actuator/health` (mgmt 8090–8095; gateway 8088).
- Validação: todos os 15 deployments Available (7 serviços + 6 postgres + rabbitmq + redis); health 200 em cada serviço; checkout completo via gateway (register → products → cart add → checkout CONFIRMED → histórico) com JWT propagado; evento `order.created` consumido pelo notification (2 linhas em `notifications`, ADR-009).
- Deploy isolado: re-apply de `k8s/payment.yaml` sozinho → só payment rollout, demais `unchanged`.
- Escala isolada: `kubectl scale deployment/catalog --replicas=2` → 2 pods Running/Ready com health 200; revertido para 1.
- Seed do catalog no cluster: categories/products/stock inseridos manualmente (mesma prática do monólito — não há migração de seed).
- Avaliação de escopo registrada em `.agents/docs/discussoes.md`.