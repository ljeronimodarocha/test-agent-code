# Task 01 — Health e logs

**Plano:** `.agents/plans/fase-5-endurecimento/plano.md`
**Status:** concluída
**Dependências:** Fase 4

## Objetivo

Padronizar observabilidade mínima: health endpoint (actuator) e logs estruturados em cada serviço.

## Passos

1. Adicionar Spring Boot Actuator em cada serviço (auth, catalog, cart, order, payment, notification, gateway).
2. Expor `/actuator/health` (e, opcionalmente, readiness/liveness).
3. Configurar logs estruturados (ex.: JSON via logback) com campos úteis (serviço, request id, nível).
4. Validar que cada serviço responde ao health e loga estruturado.

## Critérios de aceitação

- [x] `/actuator/health` responde em todos os serviços.
- [x] Logs estruturados (JSON) com contexto mínimo.

## Notas

Observabilidade mínima do §4 do plano mestre. Insumo para a Fase 6 (Prometheus/Grafana/OTel).

**Evidências (2026-12-16):**

- **Actuator:** `spring-boot-starter-web` + `spring-boot-starter-actuator` adicionados aos POMs de auth, catalog, cart, order, payment, notification; gateway ganha actuator (já é webflux). Portas HTTP de observacao: auth 8090, catalog 8091, cart 8092, order 8093, payment 8094, notification 8095; gateway na propria porta 8088. `management.endpoints.web.exposure.include=health,info` + probes habilitadas (`management.endpoint.health.probes.enabled=true`).
- **Health validado:** `/actuator/health` → 200 UP em todos os 7 (8090–8095 + 8088); `/actuator/health/readiness` do auth → 200.
- **Logs estruturados:** `logstash-logback-encoder` 8.0 + `logback-spring.xml` em cada módulo com `LogstashEncoder` e campo fixo `service`. Exemplo real (cart): `{"@timestamp":...,"message":"metadata 'authorization' validada: cart.CartService/GetCart","level":"INFO","requestId":"3fc13eba-...","service":"cart-service",...}`.
- **requestId:** `JwtAuthInterceptor` dos 6 serviços agora usa SLF4J + `MDC.put("requestId", UUID)` por chamada gRPC (logs anonimos/validados/invalidos saem estruturados); `GrpcBridge` do gateway loga a roteagem com requestId no MDC.
- **Regressão:** GET /products (200, publica) e GET /cart com token (200) apos o restart — saga e auth continuam funcionando.