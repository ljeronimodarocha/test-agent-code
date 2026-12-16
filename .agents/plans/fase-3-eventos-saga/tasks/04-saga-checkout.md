# Task 04 — Saga checkout

**Plano:** `.agents/plans/fase-3-eventos-saga/plano.md`
**Status:** concluída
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

- [x] Saga confirma pedido quando ReserveStock e Charge têm sucesso.
- [x] Falha no payment → estoque liberado, refund quando aplicável, pedido cancelled.
- [x] Eventos `order.confirmed`/`order.cancelled` publicados corretamente.
- [x] Nenhum serviço usa transação distribuída.

## Notas

ADR-006 (orquestrador) e D-002. A falha proposital no payment é o critério de sucesso da saga.

**Execução (concluída):**
- A saga foi orquestrada **no order-service** (orquestrador, ADR-006): `create` cria pedido PENDING + publica `order.created` e dispara `runSaga`.
- Saga: `ReserveStock` por item (catalog gRPC, deadline 2s) → `Charge` (payment gRPC, deadline 3s, idempotency key `order-<id>`). Sucesso → CONFIRMED + `order.confirmed`. Qualquer falha → **compensação** (`ReleaseStock` dos itens reservados + `Refund` se já cobrado) → CANCELLED + `order.cancelled`.
- **Sem transação distribuída**: cada serviço usa transação local (@Transactional); a coordenação é via gRPC (ADR-006/D-002).
- Novo RPC `ReleaseStock` no catalog-service (compensação da saga): incrementa o estoque. catalog.proto atualizado e recopiado para cart/monolith/order.
- Clientes gRPC da saga no order-service: `CatalogClientConfig` (9091) + `PaymentClientConfig` (9094).
- Monólito: `OrderService.checkout` simplificado — carrinho → CreateOrder (saga roda no order-service) → se CONFIRMED: notificação local + limpa carrinho; se CANCELLED: erro (carrinho preservado). `PaymentService` do monólito removido (cobranca agora é do order-service); beans de payment removidos do `GrpcClientConfig`.
- Validação fluxo feliz: add item → checkout → pedido CONFIRMED, estoque reservado (20→18), pagamento APPROVED, carrinho limpo.
- Validação fluxo com falha proposital (payment `failure-rate=1.0`): pedido CANCELLED, estoque liberado pela compensação, carrinho **preservado**, eventos CREATED+CANCELLED.
- Eventos capturados no RabbitMQ (fila temporária ligada a `orders.events` com `order.#`): `order.created`, `order.confirmed` e `order.cancelled` todos publicados e roteados corretamente (payload JSON com event/order_id/user_id/total/state/published_at).