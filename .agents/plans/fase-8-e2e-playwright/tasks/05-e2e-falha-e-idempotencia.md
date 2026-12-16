# Task 05 — E2E falha da saga + idempotência/retry

**Plano:** `.agents/plans/fase-8-e2e-playwright/plano.md`
**Status:** pendente
**Dependências:** 02, 03

## Objetivo

Dois cenários: (a) falha da saga com compensação (payment falhando → pedido CANCELLED + carrinho preservado); (b) retry/backoff em UNAVAILABLE (payment down → CANCELLED → recupera → checkout OK) + asserts de idempotência no banco.

## Passos

### Cenário A — falha da saga (`falha-saga.spec.ts`)
1. `failure-mode.sh set 1.0` (força falha determinística).
2. `cleanup.sh <runId>`; register USER → login; criar produto próprio (ADMIN); add to cart.
3. `POST /orders/checkout` → assert **HTTP 500** (saga falhou; corpo `{"error": ...}`).
4. `GET /orders/{id}` → assert `status=CANCELLED`.
5. `GET /cart` → assert **itens preservados** (não limpos — OrderAdapter só limpa no CONFIRMED).
6. (Opcional) estoque liberado: verificar `stock` no catalog via psql OU re-checar após restore → succeeds.
7. Teardown: `failure-mode.sh revert` + `cleanup.sh <runId>`.

### Cenário B — retry/backoff (`idempotencia-retry.spec.ts`)
1. `payment-down.sh down` (payment replicas=0).
2. Register + produto próprio + carrinho → checkout → Charge **UNAVAILABLE** → GrpcRetry (200→400ms, jitter, 3 tentativas) esgota → saga falha → **HTTP 500**, pedido `CANCELLED`.
3. `payment-down.sh up` (replicas=1, aguarda ready).
4. Checkout **novo** (novo pedido, nova key `order-<id>`) → **CONFIRMED**.
5. Assert DB: cada pedido tem 1 payment com key única `order-<id>`; sem duplicatas. (No pedido cancelado com payment down, pode não haver linha de payment — assert conforme o comportamento.)
6. Teardown: `cleanup.sh <runId>`.

## Critérios de aceitação

- [ ] Falha da saga: checkout 500 + pedido CANCELLED + carrinho preservado (compensação observável).
- [ ] Payment down: retry em UNAVAILABLE esgota → CANCELLED; recuperação → checkout CONFIRMED.
- [ ] Idempotência: 1 payment por pedido, `idempotency_key` única, sem duplicatas (assert DB).
- [ ] Cleanup remove os dados dos dois cenários (seed preservado).

## Notas

- GrpcRetry (Fase 5 / Task 02): retry **somente em UNAVAILABLE** (200ms→400ms, jitter, 3 tentativas); `DEADLINE_EXCEEDED` não retentado → 503 na borda. FAILED (payment declined) **não** é retentado → saga cancela.
- Checkout com saga falhou → `IllegalStateException` → **500** (`GrpcBridge.statusOf` default). Carrinho só é limpo no CONFIRMED (OrderAdapter).
- Idempotency key = `order-<id>`; dedup no payment via UNIQUE (ADR-007). Replay gRPC direto já coberto nos testes Java da Fase 5 / Task 03 — aqui assert no banco + cenário retry.
- D-011, D-013.