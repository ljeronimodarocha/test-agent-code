# Plano — Fase 0: Fundações

**Fonte:** `ROADMAP.md` §5 (Fase 0)
**Duração estimada:** 3–4 dias
**Pré-requisitos:** nenhum (ponto de partida)

## Objetivo

Montar a base de infra e validar os padrões que todos os serviços usarão (gRPC, JWT, RabbitMQ, Postgres por serviço) **antes** de escrever os serviços reais.

## Entregáveis

- Mono-repo com estrutura de módulos por serviço (build unificado).
- `docker-compose.yml` com RabbitMQ + Postgres (base).
- Protótipos isolados e rodando de: gRPC (com deadline/interceptor), JWT (emissão/validação) e RabbitMQ (topic + DLQ).

## Tasks

| # | Task | Depende de | Status |
|---|---|---|---|
| 01 | [Setup do mono-repo](tasks/01-setup-monorepo.md) | — | **concluída** |
| 02 | [Infra Docker Compose](tasks/02-infra-docker-compose.md) | 01 | **concluída** |
| 03 | [Lab gRPC](tasks/03-lab-grpc.md) | 01 | **concluída** |
| 04 | [Lab JWT](tasks/04-lab-jwt.md) | 01 | **concluída** |
| 05 | [Lab RabbitMQ](tasks/05-lab-rabbitmq.md) | 01, 02 | **concluída** |

## Critérios de sucesso da fase

- [x] `docker compose up` sobe RabbitMQ e um Postgres de referência.
- [x] Protótipo gRPC com deadline configurado e interceptor de metadata rodando (client ↔ server).
- [x] Protótipo JWT: emitir access/refresh e validar num segundo serviço.
- [x] Protótipo RabbitMQ: publicar num exchange topic e consumir; mensagem que falha vai para a DLQ.

## Referências

- `ARCHITECTURE.md` §4 (infra transversal) e §6 (pontos Java/gRPC).
- `.agents/docs/decisoes-tecnicas.md` (ADR-001 a ADR-005).