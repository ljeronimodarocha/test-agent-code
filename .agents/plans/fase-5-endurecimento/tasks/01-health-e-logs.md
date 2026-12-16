# Task 01 — Health e logs

**Plano:** `.agents/plans/fase-5-endurecimento/plano.md`
**Status:** pendente
**Dependências:** Fase 4

## Objetivo

Padronizar observabilidade mínima: health endpoint (actuator) e logs estruturados em cada serviço.

## Passos

1. Adicionar Spring Boot Actuator em cada serviço (auth, catalog, cart, order, payment, notification, gateway).
2. Expor `/actuator/health` (e, opcionalmente, readiness/liveness).
3. Configurar logs estruturados (ex.: JSON via logback) com campos úteis (serviço, request id, nível).
4. Validar que cada serviço responde ao health e loga estruturado.

## Critérios de aceitação

- [ ] `/actuator/health` responde em todos os serviços.
- [ ] Logs estruturados (JSON) com contexto mínimo.

## Notas

Observabilidade mínima do §4 do plano mestre. Insumo para a Fase 6 (Prometheus/Grafana/OTel).