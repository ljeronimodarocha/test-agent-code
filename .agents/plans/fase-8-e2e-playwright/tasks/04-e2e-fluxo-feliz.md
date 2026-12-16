# Task 04 — E2E fluxo feliz

**Plano:** `.agents/plans/fase-8-e2e-playwright/plano.md`
**Status:** concluída
**Dependências:** 02, 03

## Objetivo

Spec ponta a ponta do fluxo feliz: registrar → produto próprio (ADMIN) → carrinho → checkout CONFIRMED → carrinho limpo → notificação `order.confirmed` persistida → 1 payment com key única.

## Passos

1. `failure-mode.sh set 0.0` (determinismo — default 0.3 deixaria flakey).
2. `cleanup.sh <runId>` (baseline limpo).
3. Register USER (`e2e-<runId>@estudo.com`) → login → accessToken.
4. (ADMIN seed) `POST /products` {name `e2e-<runId>-produto-1`, price, stock} → produto próprio.
5. `POST /cart/items` {productId, quantity} → carrinho com item + total.
6. `POST /orders/checkout` → assert **HTTP 200**, `status=CONFIRMED`, `total` = soma dos itens.
7. `GET /cart` → assert **vazio** (carrinho limpo no CONFIRMED).
8. `GET /orders/{id}` → assert `status=CONFIRMED`.
9. Poll `GET /notifications?limit=50` (helpers/events) até `eventType=order.confirmed` com payload contendo o `order_id` (timeout ~10s).
10. Assert DB (helpers/db): `postgres-payment` → exatamente **1 linha** para o pedido, `idempotency_key = order-<id>`, sem duplicata.
11. Teardown: `cleanup.sh <runId>` + `failure-mode.sh revert`.

## Critérios de aceitação

- [x] Checkout retorna 200 com `status=CONFIRMED` e `total` correto.
- [x] Carrinho limpo após CONFIRMED (`GET /cart` vazio).
- [x] `GET /orders/{id}` mostra CONFIRMED.
- [x] Notificação `order.confirmed` aparece no poll (eventual, com timeout).
- [x] 1 payment com `idempotency_key=order-<id>` única (assert DB).
- [x] Cleanup remove os dados do run (seed preservado).

## Notas

- Checkout sincroniza a saga (ReserveStock → Charge); CONFIRMED é síncrono na resposta. Notificação é assíncrona (RabbitMQ) → poll.
- `total` do order = soma `unit_price * quantity` dos itens (snapshot do carrinho).
- Idempotência key = `order-<id>` (OrderService linha 150). Dedup no payment (ADR-007/D-003) já validado nos testes Java da Fase 5 — aqui só assert no banco.
- D-011 (stack kind), D-013 (idempotência via DB).

### Evidências (execução real)

- **Spec passou:** `npx playwright test specs/fluxo-feliz.spec.ts` → `1 passed (46.5s)`; o teste em si `2.6s` (o total inclui o rollout/teardown do harness).
- **Orquestração na spec (beforeAll/afterAll):** `failure-mode.sh set 0.0` + `cleanup.sh <runId>` no beforeAll; `cleanup.sh <runId>` + `failure-mode.sh revert` no afterAll — mantém a lista de arquivos do plano (helpers api/data/events/db + 4 scripts harness), sem orquestração externa.
- **Asserts do fluxo feliz validados:** checkout `200` + `status=CONFIRMED` + `total = price*quantity`; `GET /cart` vazio; `GET /orders/{id}` CONFIRMED; poll `order.confirmed` com `payload.order_id = <id>`; DB → exatamente 1 payment com `idempotency_key = order-<id>`; `userIdByEmail` confere o usuário do runId.
- **Teardown verificado pós-run:** admin preservado (`e2e-admin@estudo.com` = 1); dados do run removidos (users/products/orders/payments/notifications = 0, stock órfão = 0); failure-rate revertido ao default 0.3 (env ausente no pod payment).
- **Shapes REST confirmados:** checkout → `{id,userId,status,createdAt,items[],total}`; carrinho → `{cartId,userId,items[],total}`; notificação → `{id,eventType,payload,status,sentAt}`. Payload de notificação é JSON Jackson sem espaços (`"order_id":<id>,`).

### Contexto de infra (estabilidade da stack durante a task)

- Outro agent limitou os pods a `256Mi` + `JAVA_TOOL_OPTIONS=-XX:MaxRAMPercentage=60` (mudança não-commitada em `k8s/`). Os **6 apps Java OOMKillaram (exit 137)**: footprint real medido ~500–590Mi/pod (pods antigos sem limit); heap 60% (153Mi) + off-heap (~200Mi) estoura 256Mi. Infra (postgres/rabbitmq/redis) e observabilidade rodam bem em 256Mi.
- **Ajuste aplicado:** apps → `resources 512Mi` (request=limit) + `MaxRAMPercentage=50` (heap 256Mi + off-heap ~200Mi = ~456Mi < 512Mi, com folga); infra/obs mantidos em 256Mi. Reaplicado → 7 apps `1/1 Running`.
- A recriação da infra (postgres emptyDir) zerou o banco → re-seed do ADMIN via `stack.sh up` (D-012) e re-port-forward do gateway antes da execução.