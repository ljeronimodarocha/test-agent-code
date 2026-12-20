# Task 03 — Saga: publicação pós-commit (D-027)

**Plano:** `.agents/plans/fase-11-endurecimento-pos-consolidacao/plano.md`
**Status:** pendente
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

- [ ] D-027 fechado com ADR (opção registrada).
- [ ] Nenhum evento publicado antes do commit (rollback não publica fantasma — teste).
- [ ] `runSaga` fora da transação DB (transação curta).
- [ ] `mvn test` do order verde; E2E fluxo-feliz + falha-saga verdes.

## Notas

- `order_events` já existe (`V1__create_orders.sql:19-24`) mas não funciona como outbox
  hoje — a opção (a) outbox usaria essa tabela; (b) não a usa.
- A mudança do `transition` (pós-commit) interage com a saga: confirmar/cancelar já
  ocorrem fora da transação original? Verificar o fluxo real antes de mexer.
- Related: `GrpcRetry` só retenta UNAVAILABLE (D-028 — task 12).
