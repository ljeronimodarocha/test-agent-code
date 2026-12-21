# Task 03 — Saga: publicação pós-commit (D-027)

**Plano:** `.agents/plans/fase-11-endurecimento-pos-consolidacao/plano.md`
**Status:** concluída
**Dependências:** —

## Objetivo

Fechar D-027: a saga do order-service passa a publicar eventos **após o commit** da
transação DB (elimina evento fantasma/perdido) e sai da transação aberta (encurta a
transação que segura RPCs de 2–3s+).

## Passos

1. Registrar a decisão em `discussoes.md` (D-027 já aberto) + ADR em
   `decisoes-tecnicas.md`: opção **(b)** `@TransactionalEventListener(AFTER_COMMIT)`
   (meio-termo didático — tendência) vs (a) outbox (tabela `order_events` já existe,
   fica para produção). Fechar com ADR.
2. `order/src/main/java/com/estudo/order/service/OrderService.java:99-112` (`create`) e
   `:224-234` (`transition`): publicar `order.created`/`confirmed`/`cancelled` via
   `TransactionSynchronizationManager.registerSynchronization(afterCommit)` ou
   `@TransactionalEventListener(phase = AFTER_COMMIT)` — nunca dentro da transação.
3. Mover `runSaga` (ReserveStock + Charge) para **depois do commit do PENDING** — a
   transação DB persiste só o pedido pending; a saga roda fora (atualiza status via
   `transition` já pós-commit).
4. Avaliar `publisher-confirm`/`publisher-returns` no `OrderEventPublisher`
   (`order/.../events/OrderEventPublisher.java:56` — fire-and-forget hoje).
5. Validar: teste unitário de rollback (evento fantasma não publica) + E2E fluxo feliz
   e falha-saga continuam verdes.

## Critérios de aceitação

- [x] D-027 fechado com ADR (opção registrada).
- [x] Nenhum evento publicado antes do commit (rollback não publica fantasma — teste).
- [x] `runSaga` fora da transação DB (transação curta).
- [x] `mvn test` do order verde; E2E fluxo-feliz + falha-saga verdes.

## Notas

**Evidências (validado):**
- **D-027 fechado** → ADR-016 (`decisoes-tecnicas.md`) + D-027 status **Resolvido**
  (`discussoes.md`): opção (b) — publicação pós-commit via `TransactionTemplate`
  (transação curta por estado) + publicação síncrona dos eventos após o commit.
  Equivalente semântico a `@TransactionalEventListener(AFTER_COMMIT)`, síncrono e sem
  broker de eventos internos; contrato da API preservado (gateway espera o status final
  da saga na resposta do `CreateOrder`).
- **Implementação:** `order/.../service/OrderService.java` — `create` agora persiste o
  PENDING em `transactionTemplate.execute` (transação curta: order + items + event
  CREATED) e publica `order.created` **depois do commit**; `runSaga` roda fora da
  transação. `transition` (usada pela saga e por confirm/cancel) persista o novo status
  em transação curta e publica o evento após o commit. `@Transactional` removido de
  create/confirm/cancel (a transição passa a ser gerida internamente).
- **Teste:** `order/src/test/java/com/estudo/order/service/OrderServicePostCommitTest.java`
  (JUnit puro + Mockito, padrão do módulo) — 3 testes: (1) create feliz → InOrder
  commit→publishCreated→commit→publishConfirmed; (2) rollback no meio da transação do
  PENDING → rollback + nenhum evento publicado (sem fantasma); (3) charge FAILED →
  compensação (releaseStock, sem refund) + publishCancelled após commit.
- **Validação:** `mvn -pl order test` → **13 testes verdes** (10 contrato + 3 novos).
  Deploy isolado via `ci/pipeline.sh order` (rollout OK, health UP, liveness/readiness
  separados). E2E (harness stack.sh up/down): **fluxo-feliz ✓ (1.8s)** e
  **falha-saga ✓ (2.6s)** — projeto api, 2 passed.
- **publisher-confirm/publisher-returns avaliados** (passo 4): mantidos desligados
  (fire-and-forget) — consistente com a entrega aceita no estudo; o outbox futuro
  (opção (a) de D-027) cobriria a garantia de entrega. Registrado nas consequências
  do ADR-016.
