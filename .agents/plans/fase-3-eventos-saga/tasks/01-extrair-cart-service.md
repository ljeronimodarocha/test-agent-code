# Task 01 — Extrair cart-service

**Plano:** `.agents/plans/fase-3-eventos-saga/plano.md`
**Status:** pendente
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

- [ ] `cart-service` expõe GetCart/AddItem/RemoveItem/Checkout via gRPC.
- [ ] Banco próprio com carts/cart_items; carrinho por user_id.
- [ ] Cleanup de carrinhos abandonados funcionando (TTL/job).
- [ ] Tabelas removidas do monólito; dados migrados.

## Notas

ADR-004. O `Checkout` dispara a saga na task 04. Cleanup é extra didático (registrar em `.agents/docs/discussoes.md` se ampliar escopo).