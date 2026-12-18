# Task 03 — Área cliente: catálogo, carrinho, checkout, pedidos, notificações

**Plano:** `.agents/plans/fase-9-ui-front-end/plano.md`
**Status:** concluída
**Dependências:** 02

## Objetivo

Implementar as páginas do cliente consumindo o gateway: catálogo (listagem + detalhe), carrinho (add/remove/clear + total), checkout (POST `/orders/checkout` com resultado da saga), meus pedidos (listagem + detalhe com status) e notificações (listagem).

## Passos

1. Página de catálogo `/`: GET `/products` (listagem com name/price/stock/category); botão "adicionar ao carrinho" (seletor de quantidade).
2. Detalhe do produto `/products/:id`: GET `/products/{id}`.
3. Página de carrinho `/cart`: GET `/cart` (items + total); remover item (DELETE `/cart/items/{productId}`); limpar (DELETE `/cart`); botão checkout → POST `/orders/checkout`.
4. Resultado do checkout: CONFIRMED → navega para o detalhe do pedido; falha (500 com erro da saga) → mostra erro + carrinho preservado.
5. Pedidos `/orders`: GET `/orders` (listagem com badge de status); `/orders/:id`: GET `/orders/{id}` (items, total, createdAt, status).
6. Notificações `/notifications`: GET `/notifications?limit=50` (eventType, payload, status, sentAt).
7. Navegação/header com logout; CSS mínimo responsivo.
8. Validação manual contra o cluster (port-forward): registrar → adicionar produto → checkout → CONFIRMED → detalhe do pedido + notificação.

## Critérios de aceitação

- [x] Todas as páginas do cliente existem e consomem as rotas correspondentes do gateway.
- [x] Fluxo de carrinho: add/remove/clear atualiza o total corretamente.
- [x] Checkout mostra CONFIRMED (sucesso) ou erro da saga (falha, carrinho preservado).
- [x] Listagem/detalhe de pedidos mostra status (PENDING/CONFIRMED/CANCELLED).
- [x] Listagem de notificações mostra eventos (eventual — polling/botão de atualizar).
- [x] Fluxo ponta a ponta manual passa contra o cluster.

## Notas

- Notificações são globais (sem filtro por usuário) — o cliente vê todas (limitação registrada no plano).
- Falha de checkout retorna HTTP 500 (IllegalStateException do OrderAdapter) — a UI deve exibir o erro com clareza.
- O carrinho só é limpo em CONFIRMED (OrderAdapter) — em falha, itens preservados.
- A listagem `GET /orders` do gateway retorna `items: []` e `total: 0.0` (o proto ListOrders não traz itens/total por pedido) — a UI mostra 0,00 na listagem; o total real aparece no detalhe `GET /orders/{id}`.
- A UI usa `src/api/types.ts` (Product/Cart/Order/NotificationRecord) espelhando os `toView` dos adapters do gateway (shapes validados contra os adapters: CatalogAdapter, CartAdapter, OrderAdapter, NotificationAdapter).

## Evidências (validação)

- Páginas implementadas: CatalogPage (GET /products + seletor de quantidade + POST /cart/items), ProductPage (GET /products/{id}), CartPage (GET /cart, DELETE /cart/items/{id}, DELETE /cart, POST /orders/checkout; CONFIRMED navega ao detalhe; erro da saga exibido, carrinho preservado), OrdersPage (GET /orders com badge), OrderDetailPage (GET /orders/{id}), NotificationsPage (GET /notifications?limit=50 com botão Atualizar).
- `src/components/Layout.tsx`: header com NavLinks (catálogo/carrinho/pedidos/notificações + links admin se ADMIN), e-mail do usuário + logout.
- `src/App.tsx`: rotas da área cliente dentro de `<RequireAuth>` + `<Layout>`; área admin dentro de `<RequireAdmin>` + `<Layout>`.
- CSS: classes topbar/badge (CONFIRMED verde, CANCELLED vermelho, PENDING amarelo)/cart-total/detail/payload/success.
- `npm run build` OK (49 modules, tsc + vite).
- Fluxo ponta a ponta manual contra o cluster (via dev server + proxy /api): register USER (userId 30) → POST /cart/items (productId 24, qtd 2) → 200; GET /cart mostra item + total 39.8; POST /orders/checkout → id 38 CONFIRMED; GET /orders → pedido 38 CONFIRMED; GET /notifications → order.confirmed/order.created (status SENT); GET /products/24 → estoque 8 (10→2 do checkout — decrement OK).
- Observação: o catálogo estava vazio (produtos limpos pelo E2E anterior); o produto foi criado via POST /products com token ADMIN (rota de criação exige Bearer).