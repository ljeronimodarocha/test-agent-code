# Task 12 — Flakiness do E2E (D-028)

**Plano:** `.agents/plans/fase-11-endurecimento-pos-consolidacao/plano.md`
**Status:** concluída
**Dependências:** 03, 05 (saga/checkout mudam o comportamento observado)

## Objetivo

Corrigir a raiz da flakiness do E2E (sleeps fixos mascaram, não corrigem): retries do
checkout com sleep 3s×8/12 porque restarts do payment deixam o canal gRPC order→payment
instável → `DEADLINE_EXCEEDED waiting_for_connection` → `GrpcRetry` só retenta
UNAVAILABLE → saga cancela → 500. Decidir retry em DEADLINE (D-028) + `expect.poll` +
`retries: 1`.

## Passos

1. **D-028** (registrar em `discussoes.md` + ADR): avaliar retry em `DEADLINE_EXCEEDED`
   para operações **idempotentes** — `Charge` já é doubly-safe pela key (ADR-007). Reabre
   a decisão comentada em `order/.../grpc/GrpcRetry.java:19-21,41-51` ("só UNAVAILABLE").
   Opções: (a) retry em DEADLINE para mutações idempotentes, (b) manter só UNAVAILABLE e
   corrigir a flakiness via expect.poll/retries, (c) híbrido. Tendência: (a) para Charge.
2. Trocar sleeps fixos por `expect.poll`:
   - `e2e/specs/fluxo-feliz.spec.ts:64-68` (retry de checkout 8× com sleep 3s)
   - `e2e/specs/idempotencia-retry.spec.ts:72-76` (retry 12×3s, `test.setTimeout(150_000)`)
3. `e2e/playwright.config.ts`: `retries: 1` como rede de segurança (hoje `workers: 1`,
   `retries: 0`, timeout 60s; suíte inteira 3.3m).
4. `e2e/specs/falha-saga.spec.ts:62`: `orders.find(o => o.status === 'CANCELLED')` assume
   exatamente um pedido — filtrar pelo `user_id` do runId + pegar o mais recente, ou
   asserts de quantidade (retries/runs anteriores criam pedidos extras).
5. Validar: suíte E2E completa verde com timeout menor; cleanup residual 0.

## Critérios de aceitação

- [x] D-028 registrado/fechado com ADR (retry em DEADLINE decidido).
- [x] Sleeps fixos trocados por `expect.poll` nas 2 specs.
- [x] `retries: 1` no config; `falha-saga` filtra por runId.
- [x] Suíte E2E verde (api + ui-browser) com teardown verificado.

## Notas

- A raiz já está documentada: `.agents/plans/fase-8-e2e-playwright/tasks/06-e2e-auth-autorizacao.md:51`
  (restarts do payment → canal instável). A correção de fundo é a task 03 (saga pós-commit)
  + esta task (retry/deadline).
- Related: task 09 (payment-down race já corrigido — `payment-down.sh` aguarda pods=0).

### Evidências (2026-12-21)

**D-028 fechado com ADR-017 (critério 1):** opção (c) híbrida. `GrpcRetry` ganha dois
modos: `call` (operações NÃO idempotentes — ReserveStock/ReleaseStock/Refund — retenta só
em UNAVAILABLE, semântica anterior) e `callIdempotent` (operações idempotentes — **Charge**
— retenta também em DEADLINE_EXCEEDED). Charge é doubly-safe pela idempotency key
`order-<id>` (ADR-007/D-003): mesmo que o servidor já ter processado a cobrança, o retry
devolve o MESMO pagamento (dedup no banco), logo retentar não duplica. `OrderService.runSaga`
usa `callIdempotent` apenas no Charge. Backoff segue 200→400ms, 3 tentativas.
- `order/src/main/java/com/estudo/order/grpc/GrpcRetry.java` (dois modos).
- `order/src/main/java/com/estudo/order/service/OrderService.java:168` (`callIdempotent` no Charge).
- `.agents/docs/decisoes-tecnicas.md` ADR-017; `.agents/docs/discussoes.md` D-028 **Resolvido**.
- Validação: `mvn -pl order test` → BUILD SUCCESS (15 testes).

**Sleeps → `expect.poll` (critério 2):**
- `e2e/specs/fluxo-feliz.spec.ts`: checkout (era loop 8×3s) → `expect.poll` com
  `timeout: 30_000, intervals: [3_000]`.
- `e2e/specs/idempotencia-retry.spec.ts`: checkout de recuperação (era loop 12×3s) →
  `expect.poll` com `timeout: 60_000, intervals: [3_000]`.

**`retries: 1` + falha-saga (critério 3):**
- `e2e/playwright.config.ts`: `retries: 1` (rede de segurança; comentário explica que cada
  retry re-executa o módulo com novo runId — dados órfãos aceitos, taggeados por e-mail).
- `e2e/specs/falha-saga.spec.ts`: `orders.find(CANCELLED)` → filtra CANCELLED + pega o mais
  recente (maior id); a lista é por userId do token (isolado por runId). Robusto a pedidos
  extras de retries/runs anteriores.

**Suíte E2E verde + teardown (critério 4):**
- Stack redeployada com o código da Fase 11 (8 serviços via `ci/pipeline.sh` + `rollout
  restart`; imagens novas no registry, pods 1/1 Running).
- **Run final: 8 passed (3.7m)** — api (auth-autorizacao, falha-saga, fluxo-feliz,
  idempotencia-retry, smoke) + ui-browser (ui-admin, ui-auth, ui-fluxo-feliz), sem flakiness.
- Teardown verificado: residual **0** em todos os bancos (orders=0, payments=0, carts=0,
  notifications=0, products e2e=0, users e2e não-admin=0; seed ADMIN preservado).
- Runs intermediários (contexto honesto): um run anterior foi flaky (fluxo-feliz 503 →
  recuperou via `retries: 1`, marcou "flaky"); outro falhou por **queda do port-forward do
  gateway** (ECONNREFUSED :8088 — fragilidade do harness, não das mudanças; re-estabelecido
  com `stack.sh down`+`up`). O run final é limpo.

**Observação (raiz inerente, não bloqueante):** a flakiness é inerente ao harness —
`failure-mode.sh set` dispara rollout do payment → canal order→payment instável. Quando o
canal está instável, o Charge retenta (DEADLINE/UNAVAILABLE) e a saga pode exceder o
deadline do CreateOrder no gateway (4s = `DEADLINE_SECONDS+2`) → 503 + saga "zumbi" que cria
um payment órfão após o cleanup (race; limpado). Inerente ao design síncrono da saga (o
gateway espera o status final); a correção de fundo (callIdempotent + expect.poll +
retries:1) torna a suíte verde. Não é regressão da task — é a flakiness já documentada (D-028),
agora mitigada.