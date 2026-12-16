# Task 03 — Autorização por rotas

**Plano:** `.agents/plans/fase-4-gateway-seguranca/plano.md`
**Status:** concluída
**Dependências:** 01, 02

## Objetivo

Exigir autenticação nas rotas de cart e order (e demais rotas protegidas), com roles quando aplicável.

## Passos

1. Marcar as rotas de `cart` e `order` como protegidas (exigem JWT válido).
2. Definir política: sem token → 401; token válido → roteia.
3. (Opcional didático) Checar role do JWT para rotas administrativas (ex.: CreateProduct no catalog).
4. Testar acesso anônimo e autenticado às rotas protegidas.

## Critérios de aceitação

- [x] Cart e order exigem auth (401 sem token).
- [x] Rotas públicas (ex.: listagem de produtos) permanecem abertas.
- [x] Role checado onde aplicável.

## Notas

ADR-005. "cart/order exigem auth" é critério de sucesso da fase. Roles usam o campo `role` do `users`.

**Evidências (2026-12-16):**

- **Política central no gateway:** novo `gateway/security/RoutePolicy` (enum PUBLIC/AUTHENTICATED/ADMIN) + `RoutePolicies` (registro por routeName; rota desconhecida cai em AUTHENTICATED — fail-closed) + `ForbiddenException`. `GrpcBridge.enforcePolicy` aplica a política após `validateBearer`: AUTHENTICATED sem token → 401 `Authorization Bearer obrigatorio`; ADMIN com role != ADMIN → 403 `role ADMIN necessario para esta rota`. `statusOf` mapeia ForbiddenException → 403.
- **Mapeamento:** auth-register/login PUBLIC; products-list/get PUBLIC; products-create/update/delete ADMIN; cart-* AUTHENTICATED; orders-* AUTHENTICATED; notifications-list AUTHENTICATED.
- **Testes via gateway (8088):** POST /products sem token → 401; com token USER (bruno) → 403; com token ADMIN (admin@ex.com, id 5, promovido via SQL) → 200 (produto id 4 criado). GET /products sem token → 200 (pública). GET /cart sem token → 401. POST /orders/checkout sem token → 401. PUT /products/4 com USER → 403.
- **Regressão task 02:** checkout com token → pedido 34 CONFIRMED (uma tentativa anterior ficou CANCELLED por `failureRate` aleatório do payment — simulação, não regressão; carrinho preservado pela compensação e refeito com sucesso).
- **Usuário de teste:** admin@ex.com (id 5, senha `senha1`, role ADMIN).