# Task 03 — Área cliente: catálogo, carrinho, checkout, pedidos, notificações

**Plano:** `.agents/plans/fase-9-ui-front-end/plano.md`
**Status:** pendente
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

- [ ] Todas as páginas do cliente existem e consomem as rotas correspondentes do gateway.
- [ ] Fluxo de carrinho: add/remove/clear atualiza o total corretamente.
- [ ] Checkout mostra CONFIRMED (sucesso) ou erro da saga (falha, carrinho preservado).
- [ ] Listagem/detalhe de pedidos mostra status (PENDING/CONFIRMED/CANCELLED).
- [ ] Listagem de notificações mostra eventos (eventual — polling/botão de atualizar).
- [ ] Fluxo ponta a ponta manual passa contra o cluster.

## Notas

- Notificações são globais (sem filtro por usuário) — o cliente vê todas (limitação registrada no plano).
- Falha de checkout retorna HTTP 500 (IllegalStateException do OrderAdapter) — a UI deve exibir o erro com clareza.
- O carrinho só é limpo em CONFIRMED (OrderAdapter) — em falha, itens preservados.