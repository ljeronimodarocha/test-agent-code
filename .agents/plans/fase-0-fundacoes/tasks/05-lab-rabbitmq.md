# Task 05 — Lab RabbitMQ

**Plano:** `.agents/plans/fase-0-fundacoes/plano.md`
**Status:** concluída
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

- [x] Publisher e consumer trocando mensagem via exchange topic.
- [x] Retry com backoff configurado.
- [x] DLQ recebendo mensagens falhas (verificável na UI do RabbitMQ).

## Notas

ADR-003. Na Fase 3 os eventos reais (`order.*`) usarão este mesmo padrão.

**Execução (concluída):**
- Módulo `rabbitmq-lab` (spring-boot-starter-amqp) contra o RabbitMQ do compose (task 02).
- Topologia: exchange topic `lab.events` → queue `lab.queue` (routing key `order.created`); DLX `lab.dlx` → DLQ `lab.dlq`.
- Retry com backoff **exponencial** (3 tentativas; espera 500ms → 1000ms) via `RetryTemplate` no listener; `defaultRequeueRejected=false` → falha definitiva vai ao DLQ.
- **Descoberta técnica:** `factory.setRetryTemplate(...` só retrya *replies* (não o consumo) e `RetryOperationsInterceptor` é `MethodInterceptor` (não `Advice`, não entra em `setAdviceChain`). Solução: retry manual com `RetryTemplate` dentro do listener.
- Demo validada: `lab-hello` consumido; `FORCE-FAIL` falhou 3× (backoff visível na timeline ~1.5s) e foi para a DLQ (`[dlq] mensagem recebida na DLQ: FORCE-FAIL`; API mostra `deliver_get` na queue `lab.dlq`).