# Task 06 — E2E auth/autorização

**Plano:** `.agents/plans/fase-8-e2e-playwright/plano.md`
**Status:** pendente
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

- [ ] 401 sem token em rotas AUTHENTICATED (cart/orders/notifications).
- [ ] 403 com token USER em `POST /products` (rota ADMIN).
- [ ] 200 com token ADMIN em `POST /products`.
- [ ] 401 com token inválido (fail-closed).
- [ ] Cleanup remove os dados do run (seed preservado).

## Notas

- `RoutePolicies`: PUBLIC (auth-register/login, products-list/get), ADMIN (products-create/update/delete), AUTHENTICATED (cart/orders/notifications); rota desconhecida → AUTHENTICATED (fail-closed).
- `GrpcBridge`: claims null em rota não-PUBLIC → `UnauthorizedException` → 401; role != ADMIN em rota ADMIN → `ForbiddenException` → 403 ("role ADMIN necessario para esta rota").
- ADMIN via seed psql (D-012) — `register` do gateway não passa role (proto suporta, opção registrada e não aplicada).
- Token inválido: `TokenService` no gateway rejeita → 401 (fail-closed).
- D-011, D-012.