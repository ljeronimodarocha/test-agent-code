# Visão Geral — Estudo de Microsserviços

## O que é

Um estudo prático de microsserviços usando um e-commerce simplificado. O projeto começa como um **monólito de referência** e é extraído gradualmente para microsserviços, sentindo na prática as dores e as soluções de cada etapa.

## Stack

- **Linguagem/framework:** Java 21 + Spring Boot 3
- **Comunicação síncrona:** gRPC (contratos `.proto` por serviço, com deadlines e retries)
- **Eventos assíncronos:** RabbitMQ (Spring AMQP), com DLQ e retry/backoff
- **Banco:** Postgres por serviço (1 container por serviço) + Flyway
- **Autenticação:** JWT validado no gateway, propagado nos metadados gRPC
- **Notificações:** simuladas (log/console)
- **Infra:** Docker Compose (infra-only: RabbitMQ + Postgres por serviço + Redis); os serviços/apps rodam no Kubernetes (kind)

## Domínio

Loja (e-commerce) simplificada com 6 serviços:

1. `auth-service` — registro/login/JWT
2. `catalog-service` — produtos/categorias/estoque
3. `cart-service` — carrinho por usuário
4. `order-service` — pedidos + orquestrador da saga
5. `payment-service` — cobrança com idempotência
6. `notification-service` — consome eventos e simula envio

Ver `ARCHITECTURE.md` para o detalhe.

## Escopo

**Dentro do escopo:**
- Monólito de referência e extração gradual dos serviços.
- Saga pedido→pagamento com compensação.
- Eventos assíncronos com DLQ.
- Gateway REST→gRPC com validação de JWT.
- Endurecimento: health checks, retries, idempotência, testes de contrato, load test.
- Kubernetes (kind) + CI/CD por serviço + observabilidade (Prometheus/Grafana/Jaeger) — Fase 6.
- Testes E2E com Playwright (API-only + browser) — Fases 8 e 9.
- UI front-end (SPA React+Vite+TS, área cliente + admin) — Fase 9.
- Endurecimento pós-consolidação: corretividade (saga pós-commit, estoque atômico,
  checkout best-effort, monólito preserva erro gRPC, payment fora da transação), testes
  unitários dos 5 serviços críticos + contratos estendidos, E2E sem flakiness, higiene de
  CI (lint/secret scan/timeouts/concurrency), k8s endurecido (probes/CPU/securityContext),
  registry canônico — Fase 11.

**Fora do escopo (na base do estudo):**
- Notificações reais (e-mail/SMS) — apenas simuladas.
- Gateway de pagamento real — simulado com atraso/falha aleatórios.
- Kubernetes/CI-CD/observabilidade eram opcionais (Fase 6) e **foram implementados**.

## Critérios de sucesso

- `docker compose up` sobe a **infra** (RabbitMQ + Postgres por serviço + Redis); os serviços/apps rodam no Kubernetes (kind) e cada um responde sozinho.
- Fluxo completo: registrar → carrinho → checkout → pagamento → notificação.
- Falha proposital no payment → order volta a pending/cancelled (saga compensa).
- Nenhum serviço acessa banco do vizinho (verificável no compose/k8s: 1 banco por serviço).
- Escalar só o catalog (réplicas no k8s) sem mexer nos outros.
- gRPC com deadline configurado em todas as chamadas entre serviços.

## Roteiro (resumo)

| Fase | Nome | Duração |
|---|---|---|
| 0 | Fundações | 3–4 dias |
| 1 | Monólito de referência | 2 dias |
| 2 | Extração gradual (auth, catalog) | 1 semana |
| 3 | Assíncrono + saga | 1 semana |
| 4 | Gateway + segurança | 3 dias |
| 5 | Endurecimento | 1 semana |
| 6 | Produção-like (opcional) | 1–2 semanas |
| 7 | Refatoramento do jwt-lab | 1 dia |
| 8 | Testes E2E com Playwright (concluída) | — |
| 9 | UI front-end (concluída) | 4–5 dias |
| 10 | Consolidação (correções pós-Fase 9, concluída) | — |
| 11 | Endurecimento pós-consolidação (corretividade, testes, CI, k8s — concluída) | — |

Detalhe em `.agents/plans/`.