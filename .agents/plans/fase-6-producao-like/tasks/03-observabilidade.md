# Task 03 — Observabilidade

**Plano:** `.agents/plans/fase-6-producao-like/plano.md`
**Status:** pendente
**Dependências:** 01

## Objetivo

Adicionar métricas (Prometheus/Grafana) e tracing distribuído (OpenTelemetry) que cruzam os serviços.

## Passos

1. Expor métricas (Micrometer/Prometheus endpoint) em cada serviço.
2. Subir Prometheus + Grafana e criar dashboards básicos (latência, throughput, erros por serviço).
3. Instrumentar tracing com OpenTelemetry; propagar trace context entre serviços (gRPC metadata).
4. Validar que um trace do checkout cruza gateway → cart → order → payment → notification.

## Critérios de aceitação

- [ ] Métricas visíveis no Grafana por serviço.
- [ ] Traces distribuídos cruzando os serviços no checkout.
- [ ] Trace context propagado via gRPC.

## Notas

Base: health/logs da Fase 5 (task 01). OpenTelemetry + propagação de context é o ponto-chave (ensina tracing entre os serviços).