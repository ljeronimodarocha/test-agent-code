# Task 05 — Lab RabbitMQ

**Plano:** `plans/fase-0-fundacoes/plano.md`
**Status:** pendente
**Dependências:** 01, 02

## Objetivo

Validar o padrão de eventos assíncronos: exchange topic, consumidor e **DLQ** com retry/backoff.

## Passos

1. Usar o RabbitMQ do compose (task 02).
2. Configurar Spring AMQP: um exchange **topic** e uma queue ligada a um routing key de exemplo (ex.: `order.created`).
3. Publicar uma mensagem de teste e consumir num listener.
4. Configurar uma **DLQ** e uma política de retry com backoff para mensagens que falham.
5. Testar: mensagem normal entrega; mensagem que lança erro vai para a DLQ após os retries.

## Critérios de aceitação

- [ ] Publisher e consumer trocando mensagem via exchange topic.
- [ ] Retry com backoff configurado.
- [ ] DLQ recebendo mensagens falhas (verificável na UI do RabbitMQ).

## Notas

ADR-003. Na Fase 3 os eventos reais (`order.*`) usarão este mesmo padrão.