# Task 03 — Extrair payment-service

**Plano:** `.agents/plans/fase-3-eventos-saga/plano.md`
**Status:** pendente
**Dependências:** 02

## Objetivo

Extrair a cobrança para um `payment-service` com banco próprio, idempotência e um gateway externo simulado com atraso/falha aleatórios.

## Passos

1. Criar o módulo/serviço `payment-service` (Spring Boot 3 + gRPC).
2. Postgres próprio + Flyway com `payments` (id, order_id, amount, status, idempotency_key).
3. Implementar gRPC: `Charge`, `GetPayment`, `Refund`.
4. Cobrança **simulada** com gateway externo de atraso/falha aleatórios (ensina deadline/retry/timeout do gRPC).
5. Implementar **idempotency key** no proto `Charge` (deduplicar retry — ver D-003).
6. Estorno (`Refund`) acionável no cancelamento.
7. Remover tabela de pagamento do monólito e migrar dados.

## Critérios de aceitação

- [ ] `payment-service` expõe Charge/GetPayment/Refund via gRPC.
- [ ] Banco próprio com payments; idempotency_key com unicidade.
- [ ] Retry de Charge com a mesma key não duplica cobrança.
- [ ] Gateway simulado com atraso/falha aleatórios visível nos logs.

## Notas

ADR-007 (idempotência) e D-003 (onde guardar a key). A simulação de falhas é o insumo para endurecimento na Fase 5.