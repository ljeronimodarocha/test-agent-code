# Task 06 — Payment: sleep fora da transação + semântica FAILED

**Plano:** `.agents/plans/fase-11-endurecimento-pos-consolidacao/plano.md`
**Status:** concluída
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

- [x] Sleep fora da transação DB (conexão do pool liberada durante o atraso).
- [x] Semântica de FAILED (terminal vs re-tenta) decidida e registrada.
- [x] `mvn test` do payment verde (integra com task 10).

## Notas

**Evidências (validado):**
- **Passo 1 (sleep fora da transação):** `payment/.../service/PaymentService.java`
  reestruturado. O `charge` agora tem 3 fases explícitas: (1) leitura de idempotência
  **fora** de transação (key existente → devolve sem recobrar); (2) gateway externo
  simulado (sleep aleatório até `max-delay-ms` + falha aleatória) **fora** da transação
  DB — o `Thread.sleep` não segura mais a conexão do pool durante o atraso; (3) persistência
  em transação própria (`TransactionTemplate`), com o UNIQUE barrando duplicatas em corrida
  (re-leitura após violation devolve a cobrança da concorrente). O helper `chargeOnce`
  (que rodava idempotência + sleep + save dentro da transação) foi removido.
- **Passo 2 (FAILED terminal — D-035):** registrado em `.agents/docs/discussoes.md` como
  **D-035 (Resolvido, opção (a))**: FAILED é terminal — um retry com a mesma key devolve o
  FAILED existente, sem re-cobrar. Consistente com a saga que só retenta `UNAVAILABLE`
  (GrpcRetry) e com a idempotência do D-003 (a key pinuma uma única cobrança). Documentado
  no javadoc do `PaymentService.charge`.
- **Passo 3 (teste unitário):** `payment/src/test/java/com/estudo/payment/service/PaymentServiceTest.java`
  (JUnit 5 + Mockito, repository/transaction-manager mockados, sem contexto Spring nem
  banco; `spring-boot-starter-test` adicionado ao `payment/pom.xml`) — **4 testes verdes**:
  key existente devolve sem recobrar; FAILED terminal devolve o FAILED existente (não
  re-cobra); key nova cobra e retorna novo; corrida no UNIQUE re-lê a cobrança da
  concorrente. `mvn -pl payment test` → **4 verdes, BUILD SUCCESS**.
- **Validação runtime:** deploy isolado via `ci/pipeline.sh payment` (health 200). D-034
  aplicado (cache do nó limpo + `rollout restart`); jar do pod confirmado idêntico ao local
  (77291138 bytes) e com a nova estrutura (`chargeOnce` ausente; log "re lendo a cobranca
  da concorrente" presente). E2E (harness stack.sh up/down, failure-rate 0.0):
  **fluxo-feliz ✓ (790ms)** e **falha-saga ✓ (3.6s)** — payment continua cobrando/estornando
  corretamente após a reestruturação.
- Related: D-003 (idempotência por key — decisão fechada, não reabrir); ADR-007 (payments);
  D-034 (cache de imagem no kind) — workaround aplicado nesta task. Integra com a task 10
  (testes do payment) e task 13 (higiene de CI).
