# Task 02 — Infra Docker Compose

**Plano:** `.agents/plans/fase-0-fundacoes/plano.md`
**Status:** concluída
**Dependências:** 01

## Objetivo

Subir a infra base de estudo: RabbitMQ + um Postgres de referência, com volumes e healthchecks.

## Passos

1. Criar `docker-compose.yml` na raiz com: RabbitMQ (com painel de administração) e um Postgres de referência.
2. Definir volumes persistentes e `healthcheck` para ambos.
3. Expor portas padrão (RabbitMQ 5672/15672, Postgres 5432).
4. Validar `docker compose up` e confirmar que ambos ficam healthy.

## Critérios de aceitação

- [x] `docker compose up` sobe RabbitMQ e Postgres.
- [x] Healthchecks passam.
- [x] Volumes persistem dados entre restarts.

## Notas

Na Fase 2+ este compose será expandido para 1 Postgres **por serviço** (ADR-004). Manter ports/names previsíveis.

**Execução (concluída):**
- `docker-compose.yml` criado na raiz: `rabbitmq:3-management` (5672/15672) + `postgres:16` (5432), com volumes (`rabbitmq-data`, `postgres-data`) e healthchecks.
- `docker compose up -d` → ambos **healthy** (polling confirmou).
- Persistência verificada: tabela `persist_test` criada, container reiniciado, marcador (1 linha) sobreviveu.
- Painel de administração do RabbitMQ acessível (`/api/aliveness-test` → `{"status":"ok"}`).
- Credenciais de estudo: user/pass `estudo` (RabbitMQ e Postgres).