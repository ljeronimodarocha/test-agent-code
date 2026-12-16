# Task 03 — Extrair payment-service

**Plano:** `.agents/plans/fase-3-eventos-saga/plano.md`
**Status:** concluída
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

- [x] `payment-service` expõe Charge/GetPayment/Refund via gRPC.
- [x] Banco próprio com payments; idempotency_key com unicidade.
- [x] Retry de Charge com a mesma key não duplica cobrança.
- [x] Gateway simulado com atraso/falha aleatórios visível nos logs.

## Notas

ADR-007 (idempotência) e D-003 (onde guardar a key). A simulação de falhas é o insumo para endurecimento na Fase 5.

**Execução (concluída):**
- D-003 resolvido com opção (a): `idempotency_key` UNIQUE no banco (status atualizado em `.agents/docs/discussoes.md`).
- Módulo `payment` (artifactId `payment-service`): net.devh 3.1.0.RELEASE, JPA + Flyway + postgres, protobuf-maven-plugin.
- Contrato `payment.proto`: Charge/GetPayment/Refund. `ChargeRequest` leva `idempotency_key`; `ChargeResponse` leva `deduplicated`.
- Banco próprio: container `postgres-payment` (porta **5437**, DB `payment_db`); migration `V1__create_payments.sql` com `idempotency_key UNIQUE`. gRPC na porta **9094**.
- Gateway simulado: atraso aleatório (0–800ms) + falha aleatória (30%, configurável via `payment.gateway.*`); logs `[gateway]` visíveis. Falha → payment FAILED (persistido, idempotente).
- Idempotência validada: retry com mesma key → `deduplicated=true`, **uma linha** no banco; refund só de APPROVED (rejeita REFUNDED com FAILED_PRECONDITION).
- Monólito: `V6__remove_payments.sql` (dropa payments); entidade Payment + repo removidos; `PaymentService` do monólito delega via gRPC com key derivada do pedido (`order-<id>`, deadline 3s para cobrir o atraso simulado); `OrderService.checkout`: pagamento APPROVED → ConfirmOrder; FAILED → pedido permanece PENDING (compensação entra na saga/task 04).
- Migração de dados: payments (ids 1–6, keys `order-<id>`) migrados para `payment_db`.
- Isolamento validado: `payment_db` só tem payments; monólito sem payments (só notifications + flyway history).
- Fluxo ponta a ponta validado: add item → checkout (pedido 8 CONFIRMED, cobrança via gRPC com gateway simulado).