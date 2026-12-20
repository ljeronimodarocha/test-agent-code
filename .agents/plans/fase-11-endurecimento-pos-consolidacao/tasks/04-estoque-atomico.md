# Task 04 — Estoque atômico no catalog

**Plano:** `.agents/plans/fase-11-endurecimento-pos-consolidacao/plano.md`
**Status:** pendente
**Dependências:** —

## Objetivo

Eliminar o risco de **oversell**: `reserveStock` hoje é read-modify-write sem lock
(`CatalogService.java:106-115`) — duas sagas concorrentes podem passar ambas as
checagens e vender além do saldo. Adicionar também `CHECK (quantity >= 0)` e validações
de entrada no create/update.

## Passos

1. `catalog/.../repo/StockRepository.java:8-11` (JpaRepository puro): adicionar update
   atômico — `UPDATE stock SET quantity = quantity - :q WHERE product_id = :p AND
   quantity >= :q` (query nativa `@Modifying`) e checar rows affected (0 = estoque
   insuficiente → `FAILED_PRECONDITION`). OU `@Lock(LockType.WRITE)` no
   `findByProductId` (pessimista) — escolher uma e registrar o motivo.
2. Migration nova (`V2__stock_check.sql` ou similar): `ALTER TABLE stock ADD CONSTRAINT
   stock_quantity_check CHECK (quantity >= 0)`.
3. Validações em `CatalogService.create/update` (linhas 65-74, 78-88): preço/nome/estoque
   (`@Positive` ou checagem manual) — hoje aceita stock negativo e campos arbitrários.
4. Teste unitário de concorrência: duas chamadas simultâneas de `reserveStock` com
   estoque 1 → só uma passa (a outra recebe FAILED_PRECONDITION).

## Critérios de aceitação

- [ ] `reserveStock` é atômico (sem race read-modify-write) — teste de concorrência passa.
- [ ] `CHECK (quantity >= 0)` na migration (estoque negativo impossível no banco).
- [ ] Validações de entrada no create/update.
- [ ] `mvn test` do catalog verde; E2E fluxo-feliz continua verde.

## Notas

- A opção pessimista (`@Lock(WRITE)`) segura a linha até o commit — mais simples, mas
  segura a transação; a atômica (UPDATE ... WHERE) é não-bloqueante e preferível.
- Related: cache Redis do catalog (extra didático do ROADMAP) — verificar se o cache
  precisa invalidação após o reserve (consistência estoque↔cache).
