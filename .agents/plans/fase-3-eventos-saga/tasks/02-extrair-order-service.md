# Task 02 — Extrair order-service

**Plano:** `.agents/plans/fase-3-eventos-saga/plano.md`
**Status:** concluída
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

- [x] `order-service` expõe CreateOrder/GetOrder/ListOrders/CancelOrder via gRPC.
- [x] Banco próprio com orders/order_items/order_events.
- [x] Estados do pedido funcionando (pending → confirmed/cancelled).
- [x] Evento `order.created` publicado no RabbitMQ.

## Notas

ADR-004 e ADR-006. Este serviço é o **orquestrador da saga** (task 04).

**Execução (concluída):**
- Módulo `order` (artifactId `order-service`) preenchido: net.devh 3.1.0.RELEASE (server), Spring AMQP, JPA + Flyway + postgres, protobuf-maven-plugin.
- Contrato `order.proto`: CreateOrder/GetOrder/ListOrders/ConfirmOrder/CancelOrder. `ConfirmOrder` existe para a transição pending → confirmed (pagamento ainda local no monólito até a task 03).
- Banco próprio: container `postgres-order` (porta **5436**, DB `order_db`); migration `V1__create_orders.sql` (orders com status PENDING/CONFIRMED/CANCELLED + order_items com snapshot + order_events auditável). gRPC na porta **9093**.
- Máquina de estados validada: pending → confirmed (checkout) e pending → cancelled (cancelOrder); confirm após cancel rejeitado com FAILED_PRECONDITION.
- Eventos RabbitMQ: exchange `orders.events` com routing keys `order.created`/`order.confirmed`/`order.cancelled` (payload JSON). Filas/NOTIFICATION chegam na task 05.
- Monólito: `V5__remove_orders.sql` (corta FKs `payments_order_id_fkey`/`notifications_order_id_fkey`, dropa order_items/order_events/orders); entidades Order/OrderItem/OrderEvent + repos removidos; `OrderService` do monólito delega via gRPC (checkout transitional: CreateOrder → cobrança local → ConfirmOrder → notificação local → ClearCart); `OrderController` adaptado ao `OrderView`.
- Migração de dados: orders/order_items/order_events do monólito migrados para `order_db` (coluna `event_type` → `event`; sequences ajustadas).
- Isolamento validado: `order_db` só tem orders/order_items/order_events; monólito sem tabelas de pedido.
- Fluxo ponta a ponta validado: add item → checkout (pedido id 6 CONFIRMED, eventos CREATED+CONFIRMED) → get/list pedidos → carrinho limpo.
- **Bug corrigido:** `AuthFilter` capturava qualquer exceção do `chain.doFilter` e respondia "token invalido ou expirado"; corrigido para propagar erros do controller.