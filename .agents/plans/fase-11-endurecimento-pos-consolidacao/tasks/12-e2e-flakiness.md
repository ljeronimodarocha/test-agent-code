# Task 12 — Flakiness do E2E (D-028)

**Plano:** `.agents/plans/fase-11-endurecimento-pos-consolidacao/plano.md`
**Status:** pendente
**Dependências:** 03, 05 (saga/checkout mudam o comportamento observado)

## Objetivo

Corrigir a raiz da flakiness do E2E (sleeps fixos mascaram, não corrigem): retries do
checkout com sleep 3s×8/12 porque restarts do payment deixam o canal gRPC order→payment
instável → `DEADLINE_EXCEEDED waiting_for_connection` → `GrpcRetry` só retenta
UNAVAILABLE → saga cancela → 500. Decidir retry em DEADLINE (D-028) + `expect.poll` +
`retries: 1`.

## Passos

1. **D-028** (registrar em `discussoes.md` + ADR): avaliar retry em `DEADLINE_EXCEEDED`
   para operações **idempotentes** — `Charge` já é doubly-safe pela key (ADR-007). Reabre
   a decisão comentada em `order/.../grpc/GrpcRetry.java:19-21,41-51` ("só UNAVAILABLE").
   Opções: (a) retry em DEADLINE para mutações idempotentes, (b) manter só UNAVAILABLE e
   corrigir a flakiness via expect.poll/retries, (c) híbrido. Tendência: (a) para Charge.
2. Trocar sleeps fixos por `expect.poll`:
   - `e2e/specs/fluxo-feliz.spec.ts:64-68` (retry de checkout 8× com sleep 3s)
   - `e2e/specs/idempotencia-retry.spec.ts:72-76` (retry 12×3s, `test.setTimeout(150_000)`)
3. `e2e/playwright.config.ts`: `retries: 1` como rede de segurança (hoje `workers: 1`,
   `retries: 0`, timeout 60s; suíte inteira 3.3m).
4. `e2e/specs/falha-saga.spec.ts:62`: `orders.find(o => o.status === 'CANCELLED')` assume
   exatamente um pedido — filtrar pelo `user_id` do runId + pegar o mais recente, ou
   asserts de quantidade (retries/runs anteriores criam pedidos extras).
5. Validar: suíte E2E completa verde com timeout menor; cleanup residual 0.

## Critérios de aceitação

- [ ] D-028 registrado/fechado com ADR (retry em DEADLINE decidido).
- [ ] Sleeps fixos trocados por `expect.poll` nas 2 specs.
- [ ] `retries: 1` no config; `falha-saga` filtra por runId.
- [ ] Suíte E2E verde (api + ui-browser) com teardown verificado.

## Notas

- A raiz já está documentada: `.agents/plans/fase-8-e2e-playwright/tasks/06-e2e-auth-autorizacao.md:51`
  (restarts do payment → canal instável). A correção de fundo é a task 03 (saga pós-commit)
  + esta task (retry/deadline).
- Related: task 09 (payment-down race já corrigido — `payment-down.sh` aguarda pods=0).
