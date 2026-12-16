# Task 03 — Idempotência no payment

**Plano:** `.agents/plans/fase-5-endurecimento/plano.md`
**Status:** concluída
**Dependências:** 02

## Objetivo

Verificar de ponta a ponta que o retry de `Charge` com a mesma idempotency key não duplica a cobrança.

## Passos

1. Confirmar a estratégia de idempotência (ver D-003): unicidade no banco (`payments.idempotency_key` UNIQUE).
2. Implementar/validar a deduplicação no `payment-service`: mesma key → mesma cobrança (retorna o resultado anterior).
3. Testar: enviar `Charge` duas vezes com a mesma key e mesmo payload → um único registro em `payments`.
4. Testar keys diferentes → cobranças distintas.

## Critérios de aceitação

- [x] Retry com a mesma idempotency key não cria cobrança duplicada.
- [x] Keys distintas geram cobranças distintas.
- [x] Unicidade garantida no banco (constraint UNIQUE).

## Notas

ADR-007 e D-003. Decidir a estratégia (banco vs Redis) antes de implementar.

**Estratégia fechada (D-003 opcao (a)):** unicidade no banco — `payments.idempotency_key` UNIQUE (ja existe no schema `V1__create_payments.sql` e confirmada no banco: indice `payments_idempotency_key_key`). Deduplicacao no `PaymentService.charge`: key ja existente → devolve a cobranca anterior (`deduplicated=true`), sem cobrar de novo.

**Fortalecimento contra corrida (nova alteração nesta task):** duas chamadas concorrentes com a mesma key passaram pela leitura inicial e a segunda violava o UNIQUE, propagando erro em vez de devolver a existente. Correcao: cada tentativa roda em transacao propria (`TransactionTemplate`); ao estourar o UNIQUE (`DataIntegrityViolationException`), re-le em NOVA transacao e devolve a cobranca gravada pela concorrente. Detalhe do PostgreSQL: apos o estouro do UNIQUE a transacao fica "aborted" (comandos ignorados ate o fim do bloco) — por isso a re-leitura da corrida exige nova transacao, nao a mesma sessao poluida (o `entityManager.clear()` sozinho nao bastou; "current transaction is aborted").

**Evidencias (2026-12-16) — cliente gRPC `IdempotencyClient` (porta 9094):**

- **Mesma key sequencial (criterio 1):** `charge` 2x com key `idem-task03-...` → p1.id=47 `dedup=false`, p2.id=47 `dedup=true`, `sameId=true` → **1 unico registro** no `payments`.
- **Keys distintas (criterio 2):** key base e key base+"-2" → p2.id=47, p3.id=48, `distinct=true` → **cobrancas distintas**.
- **Corrida (criterio 3 + robustez):** duas chamadas simultaneas com a mesma key → c1.id=49, c2.id=49, `sameId=true`, `deduplicated` em uma → **1 unico registro** (id 49, APPROVED); log "[gateway] corrida na key=... — re lendo em nova transacao (UNIQUE barra a duplicata)".
- **Unicidade no banco (criterio 3):** `\d payments` mostra `payments_idempotency_key_key UNIQUE CONSTRAINT, btree (idempotency_key)`; consulta as keys de teste retorna 1 linha por key.
- **Regressao da saga (order → payment com o novo PaymentService):** checkout → pedido 43 CANCELLED (falha aleatoria `failureRate=0.3`, compensacao liberou estoque) e pedido **44 CONFIRMED**; payment do pedido 44 = APPROVED com `idempotency_key=order-44`; estoque do produto 3 10→9 (consistente com 1 confirmed + 1 cancelled liberado).

**Observacao:** a idempotencia protege o retry do `Charge` na saga (key = `order-<id>`); com `GrpcRetry` (Fase 5 Task 02) retenantado em UNAVAILABLE, a mesma key garante que o retry nao duplica a cobranca.