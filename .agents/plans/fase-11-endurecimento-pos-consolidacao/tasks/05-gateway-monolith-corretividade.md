# Task 05 — Gateway checkout + erros do monólito

**Plano:** `.agents/plans/fase-11-endurecimento-pos-consolidacao/plano.md`
**Status:** concluída
**Dependências:** —

## Objetivo

Dois bugs de corretividade: (1) checkout do gateway — `clearCart` falha **depois** do
`CreateOrder` CONFIRMED e propaga erro (carrinho cheio, pedido existe, retry duplica);
(2) monólito achata **todo** erro gRPC em 400 (UNAVAILABLE/DEADLINE viram "Bad Request").

## Passos

1. `gateway/.../adapter/OrderAdapter.java:77-90`: tratar `clearCart` pós-CONFIRMED como
   **best-effort** (log.warn + resposta de sucesso, pedido já confirmado) OU expor
   idempotency key no `CreateOrderRequest` para o retry não duplicar. Escolher uma e
   registrar o motivo (tendência: best-effort, menor mudança).
2. Monólito — `monolith/.../service/AuthService.java:40-43,55-58`,
   `service/OrderService.java:109`, `service/CatalogService.java:92`: mapear
   `StatusRuntimeException` **preservando o código** (UNAVAILABLE/DEADLINE → 503, como o
   gateway já faz em `statusOf`) em vez de `IllegalArgumentException` → 400.
   `monolith/.../web/ApiExceptionHandler.java:14-16` passa a mapear corretamente.
3. Validar: teste unitário do mapeamento de erro (UNAVAILABLE → 503) + E2E fluxo feliz.

## Critérios de aceitação

- [x] `clearCart` falha pós-CONFIRMED não perde o pedido (best-effort ou idempotency).
- [x] Monólito: erro de transporte (UNAVAILABLE/DEADLINE) ≠ 400 (→ 503).
- [x] `mvn test` do gateway/monolith verde; E2E fluxo-feliz verde.

## Notas

**Evidências (validado):**
- **Escolha do passo 1:** best-effort (tendência, menor mudança) em vez de idempotency
  key no `CreateOrderRequest`. `gateway/.../adapter/OrderAdapter.java` checkout: o
  `clearCart` pós-CONFIRMED agora é `.onErrorResume(err -> { log.warn(...); return
  Mono.empty(); }).then(writeJson(...))` — se o cart-service falhar (fora do ar /
  timeout), o erro é engolido com log.warn e o checkout devolve **sucesso** (pedido já
  CONFIRMED e persistido). Motivo: o pedido não se perde; o resíduo do carrinho é
  recuperável; a duplicação em retry já é mitigada pela idempotência do payment
  (`order-<id>`). Logger dedicado adicionado ao OrderAdapter.
- **Validação runtime do best-effort (definitiva):** com o carrinho escalado para 0
  no meio da saga, checkout devolve **HTTP 200, pedido 106 CONFIRMED (total 10.0)** e o
  log do gateway registra `clearCart best-effort falhou apos CONFIRMED (pedido 106):
  UNAVAILABLE: io exception` — o erro de transporte foi engolido, o pedido não se perdeu.
- **Passo 2 (monólito):** novo `monolith/.../service/GrpcServiceException.java` (preserva o
  `StatusRuntimeException` original como causa). Catches atualizados: `AuthService.register`
  e `AuthService.login` (antes `IllegalArgumentException` → 400), `OrderService.call` e
  `CatalogService.call` (antes `IllegalStateException` → 500) passam a lançar
  `GrpcServiceException`. `monolith/.../web/ApiExceptionHandler.java` ganha handler para
  `GrpcServiceException` espelhando o `GrpcBridge.statusOf` do gateway: UNAVAILABLE/
  DEADLINE_EXCEEDED → 503, NOT_FOUND → 404, INVALID_ARGUMENT → 400, FAILED_PRECONDITION →
  422, ALREADY_EXISTS → 409, UNAUTHENTICATED → 401; sem causa gRPC → 500. `IllegalArgumentException`
  → 400 preservado.
- **Passo 3 (teste unitário):** `monolith/src/test/java/com/estudo/monolith/web/ApiExceptionHandlerTest.java`
  (JUnit puro, `spring-boot-starter-test` adicionado ao `monolith/pom.xml`) — 8 testes:
  UNAVAILABLE→503, DEADLINE_EXCEEDED→503, NOT_FOUND→404, INVALID_ARGUMENT→400,
  FAILED_PRECONDITION→422, ALREADY_EXISTS→409, sem-causa→500, IllegalArgumentException→400.
- **Validação:** `mvn -pl monolith,gateway test` → **monólito 8 verdes**, gateway compila
  OK (BUILD SUCCESS). Deploy isolado do gateway via `ci/pipeline.sh gateway` (health 200;
  jar novo confirmado no pod — 64.862.992 bytes, D-034: cache do nó limpo + restart).
  Monólito não é deployado (módulo de referência, fora do `SERVICES` do pipeline).
  E2E (harness stack.sh up/down): **fluxo-feliz ✓ (1.7s)** e **falha-saga ✓ (2.1s)**.
- Related: D-025 (checkout orquestrado no gateway — decisão fechada, não reabrir).
  D-034 (cache de imagem no kind) — workaround aplicado nesta task.
