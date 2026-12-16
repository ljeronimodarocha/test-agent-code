# Task 05 — Eventos e notification

**Plano:** `.agents/plans/fase-3-eventos-saga/plano.md`
**Status:** pendente
**Dependências:** 02, 04

## Objetivo

Ligar os eventos assíncronos e extrair o `notification-service`, que consome eventos e simula o envio.

## Passos

1. Configurar exchanges/topics por evento (`order.created`, `order.confirmed`, `order.cancelled`) no RabbitMQ (ADR-003).
2. Criar o módulo/serviço `notification-service` (Spring Boot 3 + Spring AMQP).
3. Postgres próprio + Flyway com `notifications` (id, event_type, payload, status).
4. Consumir eventos e "enviar" notificação simulada (log/console) — ver D-005 sobre persistência.
5. Implementar gRPC `ListNotifications` (histórico).
6. Configurar **DLQ + backoff** para consumo com falha (extra didático).
7. Remover tabela de notificação do monólito e migrar dados.

## Critérios de aceitação

- [ ] `order.confirmed`/`order.cancelled` chegam ao notification-service.
- [ ] Notificação simulada registrada (log/console) e persistida conforme D-005.
- [ ] `ListNotifications` via gRPC funcionando.
- [ ] DLQ recebe mensagens que falharem após retries.

## Notas

ADR-003 e ADR-009. Fecha o loop de eventos. Clarificar persistência em D-005 antes de implementar.