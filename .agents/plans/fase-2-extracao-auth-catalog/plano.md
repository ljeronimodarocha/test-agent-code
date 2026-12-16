# Plano — Fase 2: Extração gradual (auth + catalog)

**Fonte:** `ROADMAP.md` §5 (Fase 2) e §6 (ordem de implementação)
**Duração estimada:** 1 semana
**Pré-requisitos:** Fase 1 (monólito + schema + registro da dor)

## Objetivo

Extrair **dois** serviços do monólito — `auth-service` e `catalog-service` — cada um com seu próprio banco e expondo gRPC. Cada extração remove as tabelas do monólito e passa a atendê-las de forma isolada.

## Entregáveis

- `auth-service`: registro/login/JWT com banco próprio (`users`) + API gRPC.
- `catalog-service`: CRUD de produtos/categorias + busca + reserva de estoque, com banco próprio (`products`, `categories`, `stock`) + cache Redis + paginação + API gRPC.
- Monólito redimensionado: tabelas de auth/catalog removidas e chamadas aos novos serviços via gRPC.

## Tasks

| # | Task | Depende de | Status |
|---|---|---|---|
| 01 | [Extrair auth-service](tasks/01-extrair-auth-service.md) | Fase 1 | **concluída** |
| 02 | [Extrair catalog-service](tasks/02-extrair-catalog-service.md) | 01 | **concluída** |

## Critérios de sucesso da fase

- [x] `auth-service` sobe com seu próprio Postgres e expõe Register/Login/Refresh/GetMe via gRPC.
- [x] `catalog-service` sobe com seu próprio Postgres + Redis e expõe o CRUD/ReserveStock via gRPC.
- [x] Nenhum serviço lê o schema do vizinho (auth não vê catalog e vice-versa).
- [x] Monólito delega auth e catalog aos serviços extraídos (via gRPC).

## Referências

- `ARCHITECTURE.md` §3 (auth-service, catalog-service).
- `.agents/docs/decisoes-tecnicas.md` ADR-002 (gRPC), ADR-004 (banco por serviço), ADR-005 (JWT).
- `ROADMAP.md` §6 (ordem: auth → catalog).