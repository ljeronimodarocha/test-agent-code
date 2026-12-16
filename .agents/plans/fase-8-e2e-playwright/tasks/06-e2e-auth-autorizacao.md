# Task 06 — E2E auth/autorização

**Plano:** `.agents/plans/fase-8-e2e-playwright/plano.md`
**Status:** concluída
**Dependências:** 02, 03

## Objetivo

Spec que valida as políticas por rota do gateway ponta a ponta: 401 sem token, 403 role insuficiente (USER em escrita de produto), 200 com ADMIN, 401 com token inválido (fail-closed).

## Passos

1. `cleanup.sh <runId>` (baseline); register USER (`e2e-<runId>@estudo.com`) → login → accessToken (USER).
2. **Sem token** → `GET /cart`, `GET /orders`, `GET /notifications` → assert **401** (corpo `{"error": ...}`).
3. **Token USER** → `POST /products` {name, price, stock} → assert **403** ("role ADMIN necessario para esta rota").
4. **Token ADMIN** (seed `e2e-admin@estudo.com`) → `POST /products` → assert **200/OK** (cria produto; captura id para cleanup).
5. **Token inválido** (ex.: `Bearer invalido`) → `GET /cart` → assert **401** (fail-closed; rota desconhecida cai em AUTHENTICATED).
6. (Opcional) token USER em rota AUTHENTICATED (`GET /cart`) → 200 (auth ok, sem ADMIN exigido).
7. Teardown: `cleanup.sh <runId>`.

## Critérios de aceitação

- [x] 401 sem token em rotas AUTHENTICATED (cart/orders/notifications).
- [x] 403 com token USER em `POST /products` (rota ADMIN).
- [x] 200 com token ADMIN em `POST /products`.
- [x] 401 com token inválido (fail-closed).
- [x] Cleanup remove os dados do run (seed preservado).

## Notas

- `RoutePolicies`: PUBLIC (auth-register/login, products-list/get), ADMIN (products-create/update/delete), AUTHENTICATED (cart/orders/notifications); rota desconhecida → AUTHENTICATED (fail-closed).
- `GrpcBridge`: claims null em rota não-PUBLIC → `UnauthorizedException` → 401; role != ADMIN em rota ADMIN → `ForbiddenException` → 403 ("role ADMIN necessario para esta rota").
- ADMIN via seed psql (D-012) — `register` do gateway não passa role (proto suporta, opção registrada e não aplicada).
- Token inválido: `TokenService` no gateway rejeita → 401 (fail-closed).
- D-011, D-012.

### Evidências (execução real contra o cluster kind `estudo`)

**Task 06 (`auth-autorizacao.spec.ts`)** — `1 passed (1.7s)`, teste em si 264ms:
- Sem token → `GET /cart`, `GET /orders`, `GET /notifications` → **401** (corpo `{"error": ...}`).
- Token USER → `POST /products` → **403** (mensagem "role ADMIN necessario para esta rota", contém "ADMIN").
- Token ADMIN (seed D-012) → `POST /products` → **200** (cria produto, id > 0).
- Token inválido (`Bearer invalido`) → `GET /cart` → **401** (fail-closed; `TokenService.verify` → JwtException → "token invalido ou expirado").
- (opcional) Token USER em rota AUTHENTICATED (`GET /cart`) → **200**.
- Cleanup remove os dados do run (seed preservado).

**Suíte completa** — `5 passed (3.3m)`: auth-autorizacao (258ms), falha-saga (3.4s), fluxo-feliz (31.5s), idempotencia-retry (29.6s), smoke (10ms). Critérios de sucesso da fase atendidos (`npx playwright test` contra o cluster kind passa).

### Correções de estabilidade (descobertas ao rodar a suíte completa)

- **`fluxo-feliz.spec.ts`**: retry no checkout (até 8 tentativas, 3s de intervalo). Causa: restarts do payment na suíte (failure-mode + replicas) deixam o canal gRPC order→payment instável → `DEADLINE_EXCEEDED waiting_for_connection` (GrpcRetry **não** retenta DEADLINE_EXCEEDED → saga cancela → 500). Cada tentativa falhada cria pedido CANCELLED (carrinho preservado); a bem-sucedida cria o CONFIRMED (carrinho limpo) — a idempotência do pedido confirmado segue válida (key `order-<id>`).
- **`harness/payment-down.sh` (`down`)**: aguarda a terminação **completa** do pod (contagem de pods `payment-*` = 0), não só `readyReplicas=0`. Causa: corrida do drain/`terminationGracePeriodSeconds` — o pod terminando ainda serve, e um Charge logo após o scale-to-0 o atingiria (retornando APPROVED em vez de UNAVAILABLE → checkout 200 em vez de 500). Métrica: contagem de pods (o campo `status.replicas` vem ausente/null quando o deployment é escalado a 0, o que quebrava um primeiro attempt com jsonpath).