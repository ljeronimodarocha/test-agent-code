# Task 01 — Extrair cart-service

**Plano:** `.agents/plans/fase-3-eventos-saga/plano.md`
**Status:** concluída
**Dependências:** Fase 2 (monólito com tabelas de carrinho)

## Objetivo

Extrair o carrinho para um `cart-service` com banco próprio e API gRPC, incluindo o cleanup de carrinhos abandonados.

## Passos

1. Criar o módulo/serviço `cart-service` (Spring Boot 3 + gRPC).
2. Postgres próprio + Flyway com `carts`, `cart_items`.
3. Implementar gRPC: `GetCart`, `AddItem`, `RemoveItem`, `Checkout` (chama `order-service` via gRPC — stub até a task 02).
4. Carrinho persistente por `user_id`; totalizar itens.
5. Implementar **cleanup de carrinhos abandonados** (job/TTL) — extra didático.
6. Remover tabelas de carrinho do monólito e migrar dados.
7. Delegar o carrinho do monólito ao serviço via gRPC.

## Critérios de aceitação

- [x] `cart-service` expõe GetCart/AddItem/RemoveItem/Checkout via gRPC.
- [x] Banco próprio com carts/cart_items; carrinho por user_id.
- [x] Cleanup de carrinhos abandonados funcionando (TTL/job).
- [x] Tabelas removidas do monólito; dados migrados.

## Notas

ADR-004. O `Checkout` dispara a saga na task 04. Cleanup é extra didático (registrar em `.agents/docs/discussoes.md` se ampliar escopo).

**Execução (concluída):**
- Módulo `cart` (artifactId `cart-service`) preenchido: net.devh 3.1.0.RELEASE (server), cliente gRPC para o catalog-service, JPA + Flyway + postgres, protobuf-maven-plugin.
- Contrato `cart.proto`: GetCart/AddItem/RemoveItem/ClearCart/Checkout. `Checkout` é **stub** (status PENDING) — order-service sai na task 02, saga na task 04. **Descoberta:** campo duplicado no proto (field 3 em CheckoutResponse) → corrigido para items=4.
- Banco próprio: container `postgres-cart` (porta **5435**, DB `cart_db`); migration `V1__create_cart.sql` (carts com `updated_at` + cart_items com snapshot de nome/preço).
- AddItem consulta o **catalog-service via gRPC** (snapshot de nome/preço) com deadline por chamada.
- Cleanup de carrinhos abandonados: `CartCleanupJob` (@Scheduled 60s) remove carts com `updated_at` anterior a `cart.cleanup.ttl-minutes` (default 30). Validado com ttl=0: job removeu 1 carrinho e o carrinho foi recriado no add seguinte.
- Monólito: `V4__remove_cart.sql` (dropa cart_items/carts); entidades Cart/CartItem + repos removidos; `CartService` do monólito delega via gRPC (deadline 2s por chamada); `CartController` adaptado ao `CartView`; `OrderService.checkout` usa o CartView do cart-service e limpa o carrinho via gRPC.
- Migração de dados: carrinho de bruno (id=1, user 1) migrado para `cart_db` (sequence ajustada).
- Isolamento validado: `cart_db` só tem carts/cart_items; monólito sem tabelas de carrinho.
- Fluxo ponta a ponta validado: login → add item (snapshot do catalog via gRPC) → get cart → checkout (pedido local + carrinho limpo via gRPC) → carrinho vazio pós-checkout.