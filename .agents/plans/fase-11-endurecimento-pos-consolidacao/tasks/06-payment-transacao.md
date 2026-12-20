# Task 06 — Payment: sleep fora da transação + semântica FAILED

**Plano:** `.agents/plans/fase-11-endurecimento-pos-consolidacao/plano.md`
**Status:** pendente
**Dependências:** —

## Objetivo

Corrigir o payment-service: (1) `Thread.sleep` (até `max-delay-ms=800`) roda **dentro da
transação aberta**, segurando conexão do pool por até 800ms por charge; (2) retry
idempotente de key com status `FAILED` nunca re-tenta a cobrança (FAILED é terminal) —
decidir/documentar explicitamente.

## Passos

1. `payment/.../service/PaymentService.java:83`: mover o `sleep(delay)` para **fora** do
   `transactionTemplate` (simular o atraso antes de abrir a transação, ou após o commit
   consoante o fluxo real). Manter a semântica do gateway de pagamento simulado.
2. `PaymentService.java:73-78` (key existente devolve o pagamento anterior qualquer
   status): decidir se `FAILED` é terminal (não re-cobra — retry devolve o FAILED
   existente) ou se re-tenta. Registrar em `discussoes.md` (consistente com a saga que só
   retenta `UNAVAILABLE` — tendência: FAILED terminal, documentar).
3. Validar: teste unitário de idempotência (mesma key → mesma cobrança; FAILED terminal
   documentado) — integra com a task 10 (testes do payment).

## Critérios de aceitação

- [ ] Sleep fora da transação DB (conexão do pool liberada durante o atraso).
- [ ] Semântica de FAILED (terminal vs re-tenta) decidida e registrada.
- [ ] `mvn test` do payment verde (integra com task 10).

## Notas

- A idempotência já é garantida por `idempotency_key UNIQUE` (`V1__create_payments.sql:8`)
  + re-leitura em nova transação após violation (`PaymentService.java:60-68`) — sólido.
- O retry da saga só retenta `UNAVAILABLE` (GrpcRetry) — FAILED não dispara retry hoje.
