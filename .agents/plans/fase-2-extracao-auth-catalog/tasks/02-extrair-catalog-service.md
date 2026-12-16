# Task 02 — Extrair catalog-service

**Plano:** `.agents/plans/fase-2-extracao-auth-catalog/plano.md`
**Status:** em-andamento
**Dependências:** 01

## Objetivo

Extrair catálogo do monólito para um `catalog-service` com banco próprio, cache Redis e API gRPC.

## Passos

1. Criar o módulo/serviço `catalog-service` (Spring Boot 3 + gRPC).
2. Provisionar Postgres próprio + migration Flyway com `products`, `categories`, `stock`.
3. Implementar gRPC: `ListProducts`, `GetProduct`, `CreateProduct`, `UpdateProduct`, `ReserveStock`.
4. Adicionar **cache Redis** (leitura de produtos) + **paginação** na listagem (extra didático).
5. Remover as tabelas de catálogo do schema do monólito e migrar dados.
6. Fazer o monólito delegar catálogo ao serviço via gRPC (com deadline).
7. Validar isolamento: catalog não vê o banco de auth (e vice-versa).

## Critérios de aceitação

- [ ] `catalog-service` expõe o CRUD + ReserveStock via gRPC.
- [ ] Banco próprio com products/categories/stock; Flyway OK.
- [ ] Cache Redis + paginação funcionando na leitura.
- [ ] Tabelas de catálogo removidas do monólito; dados migrados.
- [ ] Monólito chama catalog via gRPC com deadline.

## Notas

ADR-004. `ReserveStock` será usado pela saga da Fase 3. Cache/paginação são extras didáticos (registrar se sair do escopo em `.agents/docs/discussoes.md`).