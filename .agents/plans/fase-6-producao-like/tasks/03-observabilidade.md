# Task 03 — Observabilidade

**Plano:** `.agents/plans/fase-6-producao-like/plano.md`
**Status:** concluída
**Dependências:** 01

## Objetivo

Adicionar métricas (Prometheus/Grafana) e tracing distribuído (OpenTelemetry) que cruzam os serviços.

## Passos

1. Expor métricas (Micrometer/Prometheus endpoint) em cada serviço.
2. Subir Prometheus + Grafana e criar dashboards básicos (latência, throughput, erros por serviço).
3. Instrumentar tracing com OpenTelemetry; propagar trace context entre serviços (gRPC metadata).
4. Validar que um trace do checkout cruza gateway → cart → order → payment → notification.

## Critérios de aceitação

- [x] Métricas visíveis no Grafana por serviço.
- [x] Traces distribuídos cruzando os serviços no checkout.
- [x] Trace context propagado via gRPC.

## Notas

Base: health/logs da Fase 5 (task 01). OpenTelemetry + propagação de context é o ponto-chave (ensina tracing entre os serviços).

### Evidências (implementação)

**Stack de observabilidade** (`k8s/30-observabilidade.yaml`): Jaeger all-in-one 1.57 (OTLP HTTP `:4318`, UI `:16686`), Prometheus (scrape dos `/actuator/prometheus` dos 7 serviços, `service` via relabel), Grafana 11.2 com datasource + dashboard provisionados (`estudo-observabilidade`).

**Instrumentação (7 módulos):** `micrometer-registry-prometheus` + `micrometer-tracing-bridge-otel` + `opentelemetry-exporter-otlp`; bean `OpenTelemetry` via autoconfig; endpoint OTLP HTTP `http://jaeger:4318/v1/traces` (env `OTLP_TRACING_ENDPOINT` nos 7 manifests). Métricas gRPC automáticas do net.devh 3.1.0.

**Propagação de trace (corrigida e validada):**
- `GrpcTracing.PROPAGATOR` = `W3CTraceContextPropagator`; client injeta `traceparent`/`tracestate` nos metadados gRPC (`MetadataSetter.set` usa `this.metadata`); server extrai e cria span `CHILD_OF`.
- **Bug de assinatura corrigido** (7 módulos): `inject(Context, C carrier, TextMapSetter<C> setter)` — o código passava o setter no lugar do carrier (`setter==null` → inject retornava sem escrever). Corrigido para `PROPAGATOR.inject(Context.current(), null, new MetadataSetter(headers))`.
- **AMQP (order→notification):** `OrderEventPublisher` injeta `traceparent` nos headers AMQP (`AmqpHeaderSetter` usa o carrier=Message); `OrderEventsConsumer` extrai e processa num span filho. Bug idêntico corrigido (`inject(Context.current(), message, new AmqpHeaderSetter(message))`).
- **Gateway (WebFlux):** `Hooks.enableAutomaticContextPropagation()` em `GatewayApplication.main()` + captura/restauração de contexto no `AbstractRestAdapter.grpcCall` (boundedElastic) — sem isto o contexto se perdia na troca de thread.

**Validação no cluster (kind `estudo`):**
- Trace do checkout **unificado** (ex. `ab389d3cbdef5f20199d52924fe17c90`, 8 spans): gateway `http post` (raiz) → cart GetCart → order CreateOrder → [catalog ReserveStock, payment Charge, notification order-event ×2] → cart ClearCart; refs `CHILD_OF` não-vazias; serviços: gateway, cart-service, order-service, catalog-service, payment-service, notification-service.
- order→catalog e order→payment unificados no trace (diag-set confirmado: `carrierNull=true`, `traceparentAposInject` não-null); gateway→order com `traceparentRecebido=00-...` válido.
- Diagnósticos (`diag-tracing`, `diag-tracing-inject`, `diag-set`, `diag-tracing-server`, `diag-gateway-trace`) removidos dos 7 `GrpcTracing.java` + `AbstractRestAdapter.java`; re-build/re-deploy e re-validação sem diag.

**Métricas (Prometheus/Grafana):**
- Todos os 7 serviços `up=1` (scrape OK). Métricas HTTP (`http_server_requests_seconds_count`) e JVM (`jvm_memory_used_bytes`) presentes.
- **Correção do dashboard:** as 3 expressões gRPC usavam nomes inexistentes. Métricas reais do net.devh: `grpc_server_received_total` / `grpc_server_sent_total` (labels `rpc_method`/`rpc_service`/`service`) e `grpc_server_call_duration_seconds` (histogram, `service="order-service"`). Dashboard corrigido para esses nomes.
- Validado não-zero após tráfego: auth·Register=9, order·CreateOrder=4, catalog·GetProduct=11 / ReserveStock=11, payment·Charge=4, cart·AddItem=11.