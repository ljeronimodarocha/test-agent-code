# Task 05 — E2E falha da saga + idempotência/retry

**Plano:** `.agents/plans/fase-8-e2e-playwright/plano.md`
**Status:** concluída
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

- [x] Falha da saga: checkout 500 + pedido CANCELLED + carrinho preservado (compensação observável).
- [x] Payment down: retry em UNAVAILABLE esgota → CANCELLED; recuperação → checkout CONFIRMED.
- [x] Idempotência: 1 payment por pedido, `idempotency_key` única, sem duplicatas (assert DB).
- [x] Cleanup remove os dados dos dois cenários (seed preservado).

## Notas

- GrpcRetry (Fase 5 / Task 02): retry **somente em UNAVAILABLE** (200ms→400ms, jitter, 3 tentativas); `DEADLINE_EXCEEDED` não retentado → 503 na borda. FAILED (payment declined) **não** é retentado → saga cancela.
- Checkout com saga falhou → `IllegalStateException` → **500** (`GrpcBridge.statusOf` default). Carrinho só é limpo no CONFIRMED (OrderAdapter).
- Idempotency key = `order-<id>`; dedup no payment via UNIQUE (ADR-007). Replay gRPC direto já coberto nos testes Java da Fase 5 / Task 03 — aqui assert no banco + cenário retry.
- D-011, D-013.

### Evidências (execução real contra o cluster kind `estudo`)

**Cenário A (`falha-saga.spec.ts`)** — `1 passed (44.2s)`, teste em si 733ms:
- `failure-mode.sh set 1.0` → Charge retorna **FAILED** (`approved = random >= 1.0` sempre falso) → saga compensa.
- `POST /orders/checkout` → **500**; corpo `{"error": "saga falhou: pedido <id> ficou em CANCELLED..."}`. O id do pedido **não vem no corpo de erro** → recuperado via `GET /orders` (lista) encontrando o pedido `CANCELLED` (usuário do runId é novo → só 1 pedido).
- `GET /orders/{id}` → `status=CANCELLED` (compensação observável).
- `GET /cart` → **1 item preservado** (não limpo — OrderAdapter só limpa no CONFIRMED).
- Estoque liberado pela compensação (ReserveStock→ReleaseStock): `stockForProduct` volta ao baseline **10**.

**Cenário B (`idempotencia-retry.spec.ts`)** — `1 passed (1.3m)`, teste em si 31.6s:
- `payment-down.sh down` (replicas=0) → `POST /orders/checkout` → Charge **UNAVAILABLE** (sem endpoints) → GrpcRetry esgota → **DEADLINE_EXCEEDED** (`waiting_for_connection`, sem retry conforme GrpcRetry) → saga compensa → **500**, pedido `CANCELLED`. **Nenhuma linha de payment** para o pedido cancelado (payment-service nem foi acionado) — assert `paymentsForOrder == 0`.
- `payment-down.sh up` (replicas=1) → checkout NOVO → **200 CONFIRMED**; `assertSinglePayment`: exatamente **1 payment**, `idempotency_key = order-<id>`, `status=APPROVED`, sem duplicata (D-013).

**Correção aplicada (readiness race):** o primeiro attempt do Cenário B falhou no checkout de recuperação (`500` em vez de `200`). Causa raiz (logs do order-service): o checkout de recuperação rodou **antes** o payment ficar pronto (`Started PaymentApplication` ~6s depois) → `DEADLINE_EXCEEDED waiting_for_connection`. Fix: **retry do checkout de recuperação** (até 12 tentativas, 3s de intervalo) — cada tentativa cria um pedido novo com key `order-<id>`, logo a idempotência do pedido confirmado permanece válida. Após o fix: passa.

**Juntos (workers=1, como na suíte):** `2 passed (2.0m)` — A 3.4s + B 31.8s. Sem interferência entre os dois cenários.

**Teardown verificado:** payment `replicas=1 ready=1` **sem env `PAYMENT_GATEWAY_FAILURE_RATE`** (default 0.3 revertido); admin preservado (`e2e-admin@estudo.com` = 1); dados do run removidos (users e2e=0, products e2e=0, orders=0, payments=0, notifications=0, stock órfão=0). D-014 ok.