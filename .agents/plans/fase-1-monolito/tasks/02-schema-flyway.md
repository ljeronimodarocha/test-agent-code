# Task 02 — Schema com Flyway

**Plano:** `.agents/plans/fase-1-monolito/plano.md`
**Status:** concluída
**Dependências:** 01

## Objetivo

Criar o schema **único e compartilhado** do monólito com Flyway, cobrindo todas as tabelas do domínio.

## Passos

1. Configurar Spring Data JPA + Flyway no módulo `monolith` apontando para o Postgres de referência.
2. Escrever a migration inicial com as tabelas: `users`, `products`, `categories`, `stock`, `carts`, `cart_items`, `orders`, `order_items`, `order_events`, `payments`, `notifications`.
3. Rodar a migration e validar que o schema cria corretamente.
4. Ligar as entidades JPA às tabelas.

## Critérios de aceitação

- [x] Flyway cria todas as tabelas do domínio num único banco.
- [x] App monolítico lê/escreve nessas tabelas.

## Notas

Este schema gigante é o "alvo" da extração: na Fase 2/3 cada serviço leva as suas tabelas e remove as do vizinho.

**Execução (concluída):**
- Dependências adicionadas ao `monolith`: spring-boot-starter-data-jpa, flyway-core, flyway-database-postgresql, postgresql (driver).
- `application.properties`: datasource `jdbc:postgresql://localhost:5432/estudo` (estudo/estudo), `ddl-auto=none`, Flyway habilitado.
- Migration `V1__schema_inicial.sql` com as 11 tabelas: `users`, `products`, `categories`, `stock`, `carts`, `cart_items`, `orders`, `order_items`, `order_events`, `payments`, `notifications` (FKs e constraints; `flyway_schema_history` criado pelo Flyway).
- Domínio convertido para entidades JPA (`@Entity`/`@Table`, FKs como colunas escalares + `@Transient` para itens/estoque na resposta JSON); repositórios em memória substituídos por 11 interfaces Spring Data JPA; services reescritos para persistir no banco.
- Pré-requisito: schema `public` tinha um artefato antigo (`persist_test`, id=42) de experimentos da Fase 0 — removido para o Flyway migrar limpo.
- Validado: Flyway "Migrating schema public to version 1" + "Successfully applied"; fluxo completo (register → produto → carrinho → checkout CONFIRMED) persistiu em users/products/categories/stock/carts/orders/order_items/order_events/payments/notifications (cart_items=0 após checkout esvaziar o carrinho).