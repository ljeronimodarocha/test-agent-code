# Task 04 — E2E fluxo feliz

**Plano:** `.agents/plans/fase-8-e2e-playwright/plano.md`
**Status:** pendente
**Dependências:** 02, 03

## Objetivo

Spec ponta a ponta do fluxo feliz: registrar → produto próprio (ADMIN) → carrinho → checkout CONFIRMED → carrinho limpo → notificação `order.confirmed` persistida → 1 payment com key única.

## Passos

1. `failure-mode.sh set 0.0` (determinismo — default 0.3 deixaria flakey).
2. `cleanup.sh <runId>` (baseline limpo).
3. Register USER (`e2e-<runId>@estudo.com`) → login → accessToken.
4. (ADMIN seed) `POST /products` {name `e2e-<runId>-produto-1`, price, stock} → produto próprio.
5. `POST /cart/items` {productId, quantity} → carrinho com item + total.
6. `POST /orders/checkout` → assert **HTTP 200**, `status=CONFIRMED`, `total` = soma dos itens.
7. `GET /cart` → assert **vazio** (carrinho limpo no CONFIRMED).
8. `GET /orders/{id}` → assert `status=CONFIRMED`.
9. Poll `GET /notifications?limit=50` (helpers/events) até `eventType=order.confirmed` com payload contendo o `order_id` (timeout ~10s).
10. Assert DB (helpers/db): `postgres-payment` → exatamente **1 linha** para o pedido, `idempotency_key = order-<id>`, sem duplicata.
11. Teardown: `cleanup.sh <runId>` + `failure-mode.sh revert`.

## Critérios de aceitação

- [ ] Checkout retorna 200 com `status=CONFIRMED` e `total` correto.
- [ ] Carrinho limpo após CONFIRMED (`GET /cart` vazio).
- [ ] `GET /orders/{id}` mostra CONFIRMED.
- [ ] Notificação `order.confirmed` aparece no poll (eventual, com timeout).
- [ ] 1 payment com `idempotency_key=order-<id>` única (assert DB).
- [ ] Cleanup remove os dados do run (seed preservado).

## Notas

- Checkout sincroniza a saga (ReserveStock → Charge); CONFIRMED é síncrono na resposta. Notificação é assíncrona (RabbitMQ) → poll.
- `total` do order = soma `unit_price * quantity` dos itens (snapshot do carrinho).
- Idempotência key = `order-<id>` (OrderService linha 150). Dedup no payment (ADR-007/D-003) já validado nos testes Java da Fase 5 — aqui só assert no banco.
- D-011 (stack kind), D-013 (idempotência via DB).