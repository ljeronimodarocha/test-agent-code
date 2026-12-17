# Task 04 — Área admin: produtos (CRUD), usuários, pedidos, pagamentos

**Plano:** `.agents/plans/fase-9-ui-front-end/plano.md`
**Status:** concluída
**Dependências:** 01, 03

## Objetivo

Implementar as páginas admin (role ADMIN): gestão de produtos (listagem + criar/editar/excluir com estoque), listagem de usuários (GET `/admin/users`), todos os pedidos (GET `/admin/orders`) e pagamentos (GET `/admin/payments`).

## Passos

1. `/admin/products`: listagem (GET `/products`) + formulário de criação (POST `/products`: name/description/price/stock) + edição (PUT `/products/{id}`) + exclusão (DELETE `/products/{id}`).
2. `/admin/users`: GET `/admin/users` (id, email, role).
3. `/admin/orders`: GET `/admin/orders` (todos os pedidos com status).
4. `/admin/payments`: GET `/admin/payments` (order_id, amount, status, idempotency_key).
5. Guard: só role ADMIN; USER/não autenticado → redireciona.
6. Navegação admin (seção separada da do cliente).
7. Validação manual: login ADMIN → criar produto → aparece no catálogo do cliente; listagens renderizam.

## Critérios de aceitação

- [x] CRUD de produtos funciona (criar/editar/excluir reflete no catálogo).
- [x] Listagens de usuários/pedidos/pagamentos renderizam dados das novas rotas admin.
- [x] Guard: USER acessando `/admin/*` é redirecionado (403 da API + guard da UI).
- [x] Validação manual passa contra o cluster.

## Notas

- Register sempre cria USER (D-012) — o admin loga com o seed (`e2e-admin@estudo.com`).
- A listagem de pagamentos usa o novo RPC `ListPayments` (task 01); não há estorno na borda.
- O campo de formulário de produto é `description` opcional (o adapter trata vazio como string vazia → volta null no view).

## Evidências (validação)

- Páginas implementadas: AdminProductsPage (GET /products + formulário criar/PUT editar/DELETE excluir com nome/description/price/stock), AdminUsersPage (GET /admin/users), AdminOrdersPage (GET /admin/orders com badges), AdminPaymentsPage (GET /admin/payments: id/orderId/amount/status/idempotencyKey).
- `src/api/types.ts`: + UserRecord, PaymentRecord (shapes validados contra AuthAdapter.listUsers, OrderAdapter.listAll, PaymentAdapter.toView).
- Guard `RequireAdmin` no App.tsx (USER → `/`; não autenticado → `/login`); links admin no Layout apenas para ADMIN.
- `npm run build` OK (185.79 kB js).
- Validação manual (token ADMIN via dev proxy): POST /products → id 25 criado (5.55/stock 7); PUT /products/25 → nome/preço/estoque atualizados (6.66/3); DELETE → 200; GET /products → id 25 ausente (catálogo reflete). GET /admin/users → 200; GET /admin/orders → 200; GET /admin/payments → 200 (payment id 14, orderId 38, APPROVED, key order-38).
- Guard API (task 01): USER token → 403 nas rotas admin; sem token → 401.