# Task 04 — Saga checkout

**Plano:** `.agents/plans/fase-3-eventos-saga/plano.md`
**Status:** pendente
**Dependências:** 02, 03

## Objetivo

Orquestrar a saga pedido→pagamento no `order-service`, com compensação em caso de falha.

## Passos

1. No `order-service`, ao criar pedido (pending), orquestrar:
   - `ReserveStock` no `catalog-service` (gRPC);
   - `Charge` no `payment-service` (gRPC, com idempotency key).
2. Sucesso (ReserveStock e Charge OK) → marcar pedido `confirmed` e publicar `order.confirmed`.
3. Falha → **compensar**: liberar estoque (cancelar reserva), `Refund` se já cobrado, marcar `cancelled` e publicar `order.cancelled`.
4. Sem transação distribuída (saga/compensação, ADR-006).
5. Testar o fluxo feliz e o fluxo com falha proposital no payment.

## Critérios de aceitação

- [ ] Saga confirma pedido quando ReserveStock e Charge têm sucesso.
- [ ] Falha no payment → estoque liberado, refund quando aplicável, pedido cancelled.
- [ ] Eventos `order.confirmed`/`order.cancelled` publicados corretamente.
- [ ] Nenhum serviço usa transação distribuída.

## Notas

ADR-006 (orquestrador) e D-002. A falha proposital no payment é o critério de sucesso da saga.