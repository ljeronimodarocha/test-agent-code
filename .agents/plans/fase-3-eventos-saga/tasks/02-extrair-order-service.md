# Task 02 — Extrair order-service

**Plano:** `.agents/plans/fase-3-eventos-saga/plano.md`
**Status:** pendente
**Dependências:** 01

## Objetivo

Extrair pedidos para um `order-service` com banco próprio, máquina de estados e publicação de eventos (início da saga).

## Passos

1. Criar o módulo/serviço `order-service` (Spring Boot 3 + gRPC + Spring AMQP).
2. Postgres próprio + Flyway com `orders`, `order_items`, `order_events`.
3. Implementar gRPC: `CreateOrder`, `GetOrder`, `ListOrders`, `CancelOrder`.
4. Máquina de estados do pedido: pending → confirmed/cancelled.
5. `Checkout` do cart chama `CreateOrder` via gRPC (snapshot do carrinho).
6. Publicar eventos `order.created` (e preparar `confirmed`/`cancelled` para a task 04).
7. Remover tabelas de pedido do monólito e migrar dados.

## Critérios de aceitação

- [ ] `order-service` expõe CreateOrder/GetOrder/ListOrders/CancelOrder via gRPC.
- [ ] Banco próprio com orders/order_items/order_events.
- [ ] Estados do pedido funcionando (pending → confirmed/cancelled).
- [ ] Evento `order.created` publicado no RabbitMQ.

## Notas

ADR-004 e ADR-006. Este serviço é o **orquestrador da saga** (task 04).