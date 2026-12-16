# Task 02 — Infra Docker Compose

**Plano:** `plans/fase-0-fundacoes/plano.md`
**Status:** pendente
**Dependências:** 01

## Objetivo

Subir a infra base de estudo: RabbitMQ + um Postgres de referência, com volumes e healthchecks.

## Passos

1. Criar `docker-compose.yml` na raiz com: RabbitMQ (com painel de administração) e um Postgres de referência.
2. Definir volumes persistentes e `healthcheck` para ambos.
3. Expor portas padrão (RabbitMQ 5672/15672, Postgres 5432).
4. Validar `docker compose up` e confirmar que ambos ficam healthy.

## Critérios de aceitação

- [ ] `docker compose up` sobe RabbitMQ e Postgres.
- [ ] Healthchecks passam.
- [ ] Volumes persistem dados entre restarts.

## Notas

Na Fase 2+ este compose será expandido para 1 Postgres **por serviço** (ADR-004). Manter ports/names previsíveis.