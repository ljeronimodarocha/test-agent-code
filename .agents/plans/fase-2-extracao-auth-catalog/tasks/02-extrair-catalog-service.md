# Task 02 — Extrair catalog-service

**Plano:** `.agents/plans/fase-2-extracao-auth-catalog/plano.md`
**Status:** concluída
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

- [x] `catalog-service` expõe o CRUD + ReserveStock via gRPC.
- [x] Banco próprio com products/categories/stock; Flyway OK.
- [x] Cache Redis + paginação funcionando na leitura.
- [x] Tabelas de catálogo removidas do monólito; dados migrados.
- [x] Monólito chama catalog via gRPC com deadline.

## Notas

ADR-004. `ReserveStock` será usado pela saga da Fase 3. Cache/paginação são extras didáticos (registrar se sair do escopo em `.agents/docs/discussoes.md`).

**Execução (concluída):**
- Módulo `catalog` (artifactId `catalog-service`) preenchido: net.devh 3.1.0.RELEASE, spring-data-jpa + Flyway + postgres, spring-data-redis, protobuf-maven-plugin (grpc-java 1.63.0).
- Contrato `catalog.proto`: ListProducts (paginado) / GetProduct / CreateProduct / UpdateProduct / DeleteProduct / ReserveStock.
- Banco próprio: container `postgres-catalog` (porta **5434**, DB `catalog_db`) + Redis `estudo-redis` (6379) no compose; migration `V1__create_catalog.sql` (categories/products/stock).
- Cache Redis: `CacheConfig` com TTL 60s + key generator por página. **Descoberta técnica:** serializer padrão (JDK) falha com records ("Cannot serialize") → `GenericJackson2JsonRedisSerializer` com `DefaultTyping.EVERYTHING` (NON_FINAL não escreve `@class` em records finais → "missing type id property '@class'").
- Paginação validada via gRPC: page=0 size=1 → total=2 items=1.
- Monólito: `V3__remove_catalog.sql` (corta FK `cart_items_product_id_fkey`, dropa stock/products/categories); `User`→removido na task 01; entidades Product/Category/Stock + repos removidos; `CatalogService` do monólito delega via gRPC blocking stub com deadline por chamada (2s); `CartService`/`CatalogController` adaptados ao `ProductView`.
- Migração de dados: categoria "geral", produto "Mouse" e estoque migrados para `catalog_db` (sequences ajustadas).
- **Descoberta técnica:** `update` do catalog-service recriava o produto (delete+save → novo id); corrigido para atualizar em memória (preserva id).
- Isolamento validado: `auth_db` só tem users; `catalog_db` só tem categories/products/stock.
- Fluxo ponta a ponta validado: login via monólito→auth (gRPC), lista/create/update/delete de produtos via monólito→catalog (gRPC + cache Redis), carrinho + checkout com snapshot de produto.