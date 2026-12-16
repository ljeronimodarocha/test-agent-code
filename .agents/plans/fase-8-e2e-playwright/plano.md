# Plano — Fase 8: Testes E2E com Playwright (fluxo integrado ponta a ponta)

**Fonte:** extensão do estudo além do `ROADMAP.md` §5 (Fases 0–7). Justificada pelos critérios de sucesso do `ROADMAP.md` §7 (fluxo completo + compensação da saga). Escopo registrado em `.agents/docs/discussoes.md` (D-011).
**Duração estimada:** 2–3 dias
**Pré-requisitos:** Fases 0–7 concluídas (stack deployável no cluster kind `estudo`).

## Objetivo

Testar ponta a ponta, com **Playwright (API request, sem browser)**, o fluxo integrado completo do e-commerce em microsserviços através do **gateway (porta 8088)**: registrar → carrinho → checkout → pagamento (saga) → notificação, incluindo caminhos de falha (compensação da saga), autenticação/autorização e idempotência. Cobre os critérios de sucesso do `ROADMAP.md` §7.

## Decisões fechadas (ver `.agents/docs/discussoes.md`)

- **D-011 — Orquestração da stack de teste:** usar o **cluster kind `estudo` existente** (já deployed), com `kubectl port-forward` do gateway 8088 para a host. (Não docker-compose + processos locais; não containerizar serviços no compose.)
- **D-012 — Usuário ADMIN:** **seed via psql no harness** (bcrypt de senha fixa, `ON CONFLICT DO NOTHING`). Não altera o código da Fase 4 (o `register` do gateway não passa `role`; proto já suporta, opção registrada e não aplicada).
- **D-013 — Verificação de idempotência:** **assert no banco (psql)** + cenário de retry/backoff (payment down → UNAVAILABLE retries → CANCELLED; recupera → checkout OK). Dedup gRPC direto já coberto pelos testes Java da Fase 5 / Task 03.
- **D-014 — Limpeza dos dados dos testes:** **cascade por `runId` via psql** em cada banco de serviço (ver seção "Limpeza de dados").

## Arquitetura da suíte

```
e2e/
├── package.json              # @playwright/test (+ bcryptjs p/ hash do ADMIN no harness)
├── playwright.config.ts      # API-only; baseURL http://localhost:8088; workers=1; sem browser
├── helpers/
│   ├── api.ts                # APIRequestContext (baseURL, Bearer), register/login helpers
│   ├── data.ts               # runId, e-mail único por execução, produto próprio (ADMIN)
│   ├── events.ts             # poll assíncrono de /notifications (timeout ~10s)
│   └── db.ts                 # asserts via kubectl exec psql (payment/catalog/auth)
├── harness/
│   ├── stack.sh              # checa cluster kind, seed ADMIN, port-forward gateway, teardown
│   ├── failure-mode.sh       # set/revert payment failure-rate (0.0 feliz / 1.0 falha)
│   ├── payment-down.sh       # scale payment 0 ↔ 1 (cenário UNAVAILABLE/retry)
│   └── cleanup.sh            # limpa dados do runId em todos os bancos (D-014)
└── specs/
    ├── fluxo-feliz.spec.ts
    ├── falha-saga.spec.ts
    ├── idempotencia-retry.spec.ts
    └── auth-autorizacao.spec.ts
```

**Princípios dos testes:**
- **Autônomos:** cada spec usa um `runId` (timestamp/uuid). Registra e-mail único (`e2e-<runId>@estudo.com`) e cria **próprio produto** via `POST /products` (ADMIN) com nome `e2e-<runId>-produto-<n>` e estoque conhecido → não depende do seed residual do cluster.
- **Determinismo de pagamento:** harness controla `failure-rate` por cenário (**0.0** no feliz — default 0.3 deixaria o checkout flakey; **1.0** na falha). Reverte ao final.
- **Consistência eventual:** notificação verificada por **poll** de `GET /notifications?limit=50` até aparecer `eventType=order.confirmed` com o `order_id` (timeout ~10s), não assert síncrono.
- **Teardown:** `cleanup.sh <runId>` remove os dados criados; failure-rate revertido; payment re-escalado; port-forward encerrado. Idempotente entre execuções.

## Limpeza de dados (D-014)

O cluster tem dados residuais de execuções anteriores (users/orders/notifications das Fases 5–6). A limpeza remove **só os dados criados pelos testes**, preservando o seed (categories/produtos de referência).

**Taggeação por `runId`:**
- `users.email` = `e2e-<runId>@estudo.com` (por spec). ADMIN seed = `e2e-admin@estudo.com` (fixo, persiste entre runs).
- `products.name` = `e2e-<runId>-produto-<n>` (criados via `POST /products` como ADMIN).

**`harness/cleanup.sh <runId>` — cascade por banco (psql via `kubectl exec`):**

| Banco | SQL (cascade via FK ON DELETE CASCADE) |
|---|---|
| `catalog_db` | `DELETE FROM stock WHERE product_id IN (SELECT id FROM products WHERE name LIKE 'e2e-<runId>-%');` depois `DELETE FROM products WHERE name LIKE 'e2e-<runId>-%';` |
| `auth_db` | captura `user_ids = SELECT id FROM users WHERE email LIKE 'e2e-<runId>@%'`; depois `DELETE FROM users WHERE id IN (<user_ids>);` |
| `order_db` | captura `order_ids = SELECT id FROM orders WHERE user_id IN (<user_ids>)`; depois `DELETE FROM orders WHERE id IN (<order_ids>);` (cascata `order_items` + `order_events`) |
| `cart_db` | `DELETE FROM carts WHERE user_id IN (<user_ids>);` (cascata `cart_items`) |
| `payment_db` | `DELETE FROM payments WHERE order_id IN (<order_ids>);` |
| `notification_db` | `DELETE FROM notifications WHERE payload ~ ('"order_id":(' || <order_ids joined by '|'> || ')[,}]');` (payload é JSON com `order_id`) |

**Ordem:** catalog → auth (captura user_ids) → order (captura order_ids) → cart → payment → notification. (user_ids/order_ids são coletados antes dos deletes para os cascata downstream.)

**Opcionais:** `--purge-admin` remove `e2e-admin@estudo.com`; `--reset-stock` restaura o estoque do seed ao baseline (higiene).

**Quando roda:** `cleanup.sh <runId>` roda **antes** (baseline limpo) e **depois** (teardown) de cada execução da suíte. Idempotente (LIKE/IN sem correspondência = no-op).

## Tasks

| # | Task | Depende de | Status |
|---|---|---|---|
| 01 | [Scaffold do projeto E2E](tasks/01-scaffold-e2e.md) | — | **concluída** |
| 02 | [Harness de stack (kind)](tasks/02-harness-stack.md) | 01 | **concluída** |
| 03 | [Limpeza de dados dos testes](tasks/03-cleanup-dados.md) | 02 | **concluída** |
| 04 | [E2E fluxo feliz](tasks/04-e2e-fluxo-feliz.md) | 02, 03 | **concluída** |
| 05 | [E2E falha da saga + idempotência/retry](tasks/05-e2e-falha-e-idempotencia.md) | 02, 03 | **concluída** |
| 06 | [E2E auth/autorização](tasks/06-e2e-auth-autorizacao.md) | 02, 03 | **concluída** |

## Cenários de teste (detalhados)

### Fluxo feliz (`fluxo-feliz.spec.ts`) — failure-rate=0.0
1. Register USER → login → accessToken.
2. (ADMIN seed) `POST /products` {name, price, stock} → produto próprio.
3. `POST /cart/items` {productId, quantity} → carrinho com item + total.
4. `POST /orders/checkout` → **HTTP 200**, order `status=CONFIRMED`, `total` = soma dos itens.
5. `GET /cart` → **vazio** (carrinho limpo no CONFIRMED).
6. `GET /orders/{id}` → `status=CONFIRMED`.
7. **Poll** `GET /notifications` → aparece `eventType=order.confirmed` com payload contendo o `order_id`.
8. **Idempotência (DB):** `postgres-payment` → exatamente **1 linha** de payment para o pedido, `idempotency_key = order-<id>`, sem duplicata.

### Falha da saga (`falha-saga.spec.ts`) — failure-rate=1.0
1. Register USER → login; criar produto próprio (ADMIN); add to cart.
2. `POST /orders/checkout` → **HTTP 500** (saga falhou; corpo `{"error": ...}`).
3. `GET /orders/{id}` → `status=CANCELLED`.
4. `GET /cart` → **itens preservados** (não limpos).
5. (Opcional) estoque liberado: re-checar após restore → succeeds, OU verificar `stock` no catalog via psql.
6. Reverter failure-rate.

### Idempotência + retry/backoff (`idempotencia-retry.spec.ts`)
1. `payment-down.sh down` (payment replicas=0).
2. Register + produto + carrinho → checkout → Charge **UNAVAILABLE** → GrpcRetry (200→400ms, 3 tentativas) esgota → saga falha → **HTTP 500**, pedido `CANCELLED`.
3. `payment-down.sh up` (replicas=1, aguarda ready).
4. Checkout **novo** (novo pedido, nova key) → **CONFIRMED**.
5. **DB:** cada pedido tem 1 payment com key única `order-<id>`; sem duplicatas.

### Auth / autorização (`auth-autorizacao.spec.ts`)
1. Sem token → `GET /cart`, `GET /orders`, `GET /notifications` → **401** (`{"error": ...}`).
2. Token USER → `POST /products` → **403** ("role ADMIN necessario").
3. Token ADMIN → `POST /products` → **200/OK** (cria produto).
4. Token inválido → **401** (fail-closed).

## Critérios de sucesso da fase (espelha `ROADMAP.md` §7)

- [x] `e2e/` roda com `npx playwright test` contra o cluster kind (gateway 8088 via port-forward) e **passa**.
- [x] Fluxo completo: registrar → carrinho → checkout → pagamento → **notificação** (happy path, CONFIRMED + `order.confirmed` persistido).
- [x] Falha proposital no payment → pedido **CANCELLED** + carrinho preservado (saga compensa).
- [x] Retry/backoff em UNAVAILABLE (payment down) → CANCELLED; recuperação → checkout OK.
- [x] Idempotência: 1 payment por pedido, `idempotency_key` única, sem duplicatas (assert DB).
- [x] Auth: 401 sem token, 403 role insuficiente, 200 ADMIN, 401 token inválido.
- [x] **Limpeza:** `cleanup.sh <runId>` remove todos os dados criados (users/products/carts/orders/payments/notifications) sem tocar o seed; idempotente entre execuções.
- [x] Harness reverte estado (failure-rate, payment replicas, port-forward).

## Referências

- `ROADMAP.md` §7 (critérios de sucesso: fluxo completo + compensação da saga).
- `ARCHITECTURE.md` §5 (fluxo principal de checkout) e §3 (superfície gRPC por serviço).
- `.agents/docs/discussoes.md` D-011 (orquestração da stack), D-012 (ADMIN), D-013 (idempotência), D-014 (limpeza).
- `.agents/docs/decisoes-tecnicas.md` ADR-005 (JWT), ADR-006 (saga), ADR-007 (idempotência), ADR-009 (notificações).
- Fase 5 / Task 03 (idempotência já validada nos testes Java — base para o assert E2E).