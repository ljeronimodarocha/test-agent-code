# Plano — Fase 4: Gateway + segurança

**Fonte:** `ROADMAP.md` §5 (Fase 4)
**Duração estimada:** 3 dias
**Pré-requisitos:** Fase 3 (serviços extraídos, saga funcionando)

## Objetivo

Colocar um **API Gateway** (Spring Cloud Gateway) na borda: REST externo → gRPC interno, validação de JWT e propagação do token nos metadados gRPC. Cart e order passam a exigir autenticação.

## Entregáveis

- `gateway` com Spring Cloud Gateway roteando REST → gRPC para os serviços.
- Validação de JWT no gateway + propagação do token nos metadados gRPC.
- Cart e order exigindo auth (rotas protegidas).

## Tasks

| # | Task | Depende de | Status |
|---|---|---|---|
| 01 | [Gateway REST→gRPC](tasks/01-gateway-rest-para-grpc.md) | Fase 3 | concluída |
| 02 | [Propagação de JWT](tasks/02-jwt-propagacao-metadata.md) | 01 | concluída |
| 03 | [Autorização por rotas](tasks/03-autorizacao-por-rotas.md) | 01, 02 | concluída |

## Critérios de sucesso da fase

- [x] Gateway roteia REST externo para gRPC interno nos serviços.
- [x] JWT validado no gateway; token propagado nos metadados gRPC.
- [x] Cart e order exigem auth (sem token → 401).

## Referências

- `ARCHITECTURE.md` §1 (diagrama com gateway), §2 (regra 4) e §4.
- `.agents/docs/decisoes-tecnicas.md` ADR-002 (gRPC), ADR-005 (JWT).