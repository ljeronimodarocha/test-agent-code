# Task 04 — Área admin: produtos (CRUD), usuários, pedidos, pagamentos

**Plano:** `.agents/plans/fase-9-ui-front-end/plano.md`
**Status:** pendente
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

- [ ] CRUD de produtos funciona (criar/editar/excluir reflete no catálogo).
- [ ] Listagens de usuários/pedidos/pagamentos renderizam dados das novas rotas admin.
- [ ] Guard: USER acessando `/admin/*` é redirecionado (403 da API + guard da UI).
- [ ] Validação manual passa contra o cluster.

## Notas

- Register sempre cria USER (D-012) — o admin loga com o seed (`e2e-admin@estudo.com`).
- A listagem de pagamentos usa o novo RPC `ListPayments` (task 01); não há estorno na borda.