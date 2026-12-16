# Task 03 — Autorização por rotas

**Plano:** `.agents/plans/fase-4-gateway-seguranca/plano.md`
**Status:** pendente
**Dependências:** 01, 02

## Objetivo

Exigir autenticação nas rotas de cart e order (e demais rotas protegidas), com roles quando aplicável.

## Passos

1. Marcar as rotas de `cart` e `order` como protegidas (exigem JWT válido).
2. Definir política: sem token → 401; token válido → roteia.
3. (Opcional didático) Checar role do JWT para rotas administrativas (ex.: CreateProduct no catalog).
4. Testar acesso anônimo e autenticado às rotas protegidas.

## Critérios de aceitação

- [ ] Cart e order exigem auth (401 sem token).
- [ ] Rotas públicas (ex.: listagem de produtos) permanecem abertas.
- [ ] Role checado onde aplicável.

## Notas

ADR-005. "cart/order exigem auth" é critério de sucesso da fase. Roles usam o campo `role` do `users`.