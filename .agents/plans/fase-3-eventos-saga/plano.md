# Plano — Fase 3: Assíncrono + saga

**Fonte:** `ROADMAP.md` §5 (Fase 3) e §6 (ordem de implementação)
**Duração estimada:** 1 semana
**Pré-requisitos:** Fase 2 (auth + catalog extraídos)

## Objetivo

Extrair `cart`, `order` e `payment`, ligar o **RabbitMQ** para eventos assíncronos e implementar a **saga pedido→pagamento** com compensação (orquestrador no `order-service`). Fecha o loop com `notification-service`.

## Entregáveis

- `cart-service`, `order-service`, `payment-service`, `notification-service` extraídos, cada com banco próprio.
- Eventos `order.created/confirmed/cancelled` publicados via RabbitMQ; `notification-service` consome.
- Saga pedido→pagamento orquestrada no `order-service` com compensação (cancelar/estornar).
- Cleanup de carrinhos abandonados (TTL/job) no cart.

## Tasks

| # | Task | Depende de | Status |
|---|---|---|---|
| 01 | [Extrair cart-service](tasks/01-extrair-cart-service.md) | Fase 2 | **concluída** |
| 02 | [Extrair order-service](tasks/02-extrair-order-service.md) | 01 | **concluída** |
| 03 | [Extrair payment-service](tasks/03-extrair-payment-service.md) | 02 | **concluída** |
| 04 | [Saga checkout](tasks/04-saga-checkout.md) | 02, 03 | **concluída** |
| 05 | [Eventos e notification](tasks/05-eventos-e-notification.md) | 02, 04 | **concluída** |

## Critérios de sucesso da fase

- [x] Cart/order/payment/notification sobem com bancos próprios.
- [x] Checkout dispara a saga: ReserveStock → Charge → confirmar/cancelar.
- [x] Falha proposital no payment → pedido volta a pending/cancelled (saga compensa, libera estoque, estorna).
- [x] Eventos `order.*` publicados; `notification-service` consome e simula envio.
- [x] Nenhum serviço acessa banco do vizinho.

## Referências

- `ARCHITECTURE.md` §3 (cart/order/payment/notification) e §5 (fluxo de checkout).
- `.agents/docs/decisoes-tecnicas.md` ADR-003 (RabbitMQ), ADR-006 (saga orquestrada), ADR-007 (idempotência).
- `.agents/docs/discussoes.md` D-002 (orquestrador), D-003 (idempotência), D-005 (notificações).