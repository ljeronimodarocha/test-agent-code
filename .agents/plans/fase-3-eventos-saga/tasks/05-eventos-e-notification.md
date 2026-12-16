# Task 05 — Eventos e notification

**Plano:** `.agents/plans/fase-3-eventos-saga/plano.md`
**Status:** concluída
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

- [x] `order.confirmed`/`order.cancelled` chegam ao notification-service.
- [x] Notificação simulada registrada (log/console) e persistida conforme D-005.
- [x] `ListNotifications` via gRPC funcionando.
- [x] DLQ recebe mensagens que falharem após retries.

## Notas

ADR-003 e ADR-009. Fecha o loop de eventos. Clarificar persistência em D-005 antes de implementar.

**Execução (concluída):**
- **D-005 resolvido — opção (b)**: consome evento → simula envio (log/console) + persiste em `notifications` (banco próprio porta 5438 `notification_db`, `V1__create_notifications.sql`). ADR-009 atualizado.
- Topologia (task passo 1): fila `notification.queue` ligada ao exchange `orders.events` com **topic por evento** — bindings `order.created`, `order.confirmed`, `order.cancelled` (uma binding por routing key).
- **DLQ + backoff (passo 6)**: retry de consumo com backoff exponencial (3 tentativas, 500ms×2, max 2s) + `defaultRequeueRejected=false` → dead-letter `notification.dlx` → DLQ `notification.dlq` (padrão do rabbitmq-lab).
- gRPC `ListNotifications` (9095, net.devh): histórico com limite opcional. Monolito delega via gRPC (cliente 9095) e expõe `GET /notifications?limit=N` (protegido pelo AuthFilter).
- Monolito: tabela `notifications` removida (`V7__remove_notifications.sql`); **15 linhas legadas migradas** para `notification_db.notifications` (event_type=`order.confirmed`, status=SENT). `Notification`/`NotificationRepository` locais removidos; `OrderService.checkout` do monolito não notifica mais localmente (notificação virou assíncrona via evento).
- **Descoberta (Spring AMQP 3.1.7)**: a lista de confiança de deserialização é lida por `SerializationUtils` direto de `System.getProperty`/`System.getenv` (não do Spring Environment) — `spring.amqp.deserialization.trust.all` em application.properties NÃO funciona. Correção cirúrgica: `SimpleMessageConverter.addAllowedListPatterns("java.util.LinkedHashMap", "java.util.HashMap")` no converter do container factory (a serialização JDK grava a hierarquia de classes: descriptor do LinkedHashMap inclui o superclass HashMap).
- Validações: checkout feliz → `order.created` + `order.confirmed` consumidos (log + persistência ids 16/17); checkout com falha (payment failure-rate=1.0) → `order.cancelled` consumido (id 19); payload inválido (string) → 3 retries → **1 mensagem na DLQ**; `GET /notifications?limit=3` via monolito → histórico ok (401 sem token).