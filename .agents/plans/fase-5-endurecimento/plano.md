# Plano — Fase 5: Endurecimento

**Fonte:** `ROADMAP.md` §5 (Fase 5)
**Duração estimada:** 1 semana
**Pré-requisitos:** Fase 4 (gateway + segurança)

## Objetivo

Endurecer o sistema: health checks, retries com backoff, idempotência no payment, testes de contrato e load test no catalog.

## Entregáveis

- Health endpoint (actuator) + logs estruturados em cada serviço.
- Retries com backoff e deadlines em todas as chamadas gRPC.
- Idempotência verificada no payment.
- Testes de contrato entre serviços.
- Load test no catalog (k6/ghz).

## Tasks

| # | Task | Depende de | Status |
|---|---|---|---|
| 01 | [Health e logs](tasks/01-health-e-logs.md) | Fase 4 | concluída |
| 02 | [Deadlines, retries e backoff](tasks/02-deadlines-retries-backoff.md) | 01 | concluída |
| 03 | [Idempotência no payment](tasks/03-idempotencia-payment.md) | 02 | concluída |
| 04 | [Testes de contrato](tasks/04-testes-de-contrato.md) | 02 | concluída |
| 05 | [Load test no catalog](tasks/05-load-test-catalog.md) | 02 | concluída |

## Critérios de sucesso da fase

- [x] Cada serviço expõe health (actuator) e loga estruturado.
- [x] Toda chamada gRPC entre serviços tem deadline configurado.
- [x] Retry no payment com a mesma idempotency key não duplica cobrança.
- [x] Testes de contrato validam os `.proto`/integração entre serviços.
- [x] Load test no catalog roda e mede latência/throughput.

## Referências

- `ROADMAP.md` §5 (Fase 5) e §7 (critérios de sucesso).
- `.agents/docs/decisoes-tecnicas.md` ADR-002 (deadline/retry), ADR-007 (idempotência).
- `.agents/docs/discussoes.md` D-003 (idempotência), D-004 (testes de contrato).