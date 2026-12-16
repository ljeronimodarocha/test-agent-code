# Plano — Fase 6: Produção-like (opcional)

**Fonte:** `ROADMAP.md` §5 (Fase 6)
**Duração estimada:** 1–2 semanas (opcional)
**Pré-requisitos:** Fase 5 (endurecimento)

## Objetivo

Levar o estudo a um cenário próximo de produção: Kubernetes, CI/CD por serviço e observabilidade com Prometheus/Grafana + tracing (OpenTelemetry).

## Entregáveis

- Manifestos/Helm para rodar os serviços em Kubernetes.
- CI/CD por serviço (build + teste + deploy independentes).
- Observabilidade: métricas (Prometheus/Grafana) + tracing (OpenTelemetry).

## Tasks

| # | Task | Depende de | Status |
|---|---|---|---|
| 01 | [Kubernetes](tasks/01-kubernetes.md) | Fase 5 | concluída |
| 02 | [CI/CD por serviço](tasks/02-cicd-por-servico.md) | 01 | concluída |
| 03 | [Observabilidade](tasks/03-observabilidade.md) | 01 | concluída |

## Critérios de sucesso da fase

- [x] Serviços rodam em Kubernetes com deploy isolado por serviço.
- [x] CI/CD permite build/test/deploy de um serviço sem afetar os outros.
- [x] Métricas e tracing visíveis em Grafana; traces cruzam os serviços.

## Referências

- `ROADMAP.md` §5 (Fase 6).
- `.agents/docs/decisoes-tecnicas.md` ADR-008 (mono-repo → possível multi-repo aqui).
- Fase 5 (health/logs) como base da observabilidade.