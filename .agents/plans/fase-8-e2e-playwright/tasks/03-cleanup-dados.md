# Task 03 — Limpeza de dados dos testes

**Plano:** `.agents/plans/fase-8-e2e-playwright/plano.md`
**Status:** pendente
**Dependências:** 02

## Objetivo

Script `cleanup.sh <runId>` que remove **só os dados criados pelos testes** (cascade por `runId` via psql em cada banco de serviço), preservando o seed. Roda antes (baseline) e depois (teardown) de cada execução.

## Passos

1. Criar `e2e/harness/cleanup.sh <runId>` com cascade por banco (psql via `kubectl -n estudo exec deploy/postgres-<svc> -- psql -U estudo -d <db>`):
   - **catalog_db:** `DELETE FROM stock WHERE product_id IN (SELECT id FROM products WHERE name LIKE 'e2e-<runId>-%');` depois `DELETE FROM products WHERE name LIKE 'e2e-<runId>-%';`
   - **auth_db:** captura `user_ids = SELECT id FROM users WHERE email LIKE 'e2e-<runId>@%'`; depois `DELETE FROM users WHERE id IN (<user_ids>);`
   - **order_db:** captura `order_ids = SELECT id FROM orders WHERE user_id IN (<user_ids>)`; depois `DELETE FROM orders WHERE id IN (<order_ids>);` (cascata `order_items` + `order_events`).
   - **cart_db:** `DELETE FROM carts WHERE user_id IN (<user_ids>);` (cascata `cart_items`).
   - **payment_db:** `DELETE FROM payments WHERE order_id IN (<order_ids>);`
   - **notification_db:** `DELETE FROM notifications WHERE payload ~ ('"order_id":(' || <order_ids joined by '|'> || ')[,}]');` (payload é JSON com `order_id`).
2. Ordem: catalog → auth (captura user_ids) → order (captura order_ids) → cart → payment → notification. user_ids/order_ids coletados antes dos deletes downstream.
3. Flags opcionais: `--purge-admin` (remove `e2e-admin@estudo.com`), `--reset-stock` (restaura estoque do seed ao baseline).
4. Integrar no harness: `stack.sh up` chama `cleanup.sh <runId>` antes; teardown chama depois. Idempotente (LIKE/IN sem correspondência = no-op).
5. Validar: criar dados de teste sintéticos com um `runId`, rodar cleanup, confirmar que sumiram e que o seed (categories/produtos de referência) permanece.

## Critérios de aceitação

- [ ] `cleanup.sh <runId>` remove users/products/carts/orders(order_items+order_events)/payments/notifications criados pelo run.
- [ ] Seed (categories + produtos de referência) **preservado**.
- [ ] Idempotente: rodar duas vezes / runId sem dados = no-op sem erro.
- [ ] Integrado no harness (pré + pós execução).

## Notas

- Schemas confirmados no cluster (Fase 8): `users(id,email UNIQUE,password_hash,role)`; `products(id,name,description,price,category_id FK)`; `stock(id,product_id UNIQUE,quantity)`; `carts(id,user_id UNIQUE)` + `cart_items(cart_id FK ON DELETE CASCADE)`; `orders(id,user_id,status)` + `order_items(order_id FK CASCADE)` + `order_events(order_id FK CASCADE)`; `payments(id,order_id,amount,status,idempotency_key UNIQUE)`; `notifications(id,event_type,payload,status,sent_at)`.
- `cart_items`/`order_items`/`order_events` cascata via FK `ON DELETE CASCADE` → basta deletar `carts`/`orders`.
- `payments` não tem FK para `orders` (cross-DB) → delete por `order_id IN (...)`.
- Notification payload é JSON (`{"event":...,"order_id":...,"user_id":...,"total":...}`) → delete por regex `"order_id":<id>[,}]`.
- D-014.