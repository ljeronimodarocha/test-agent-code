# Task 04 — Estoque atômico no catalog

**Plano:** `.agents/plans/fase-11-endurecimento-pos-consolidacao/plano.md`
**Status:** concluída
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

- [x] `reserveStock` é atômico (sem race read-modify-write) — teste de concorrência passa.
- [x] `CHECK (quantity >= 0)` na migration (estoque negativo impossível no banco).
- [x] Validações de entrada no create/update.
- [x] `mvn test` do catalog verde; E2E fluxo-feliz continua verde.

## Notas

**Evidências (validado):**
- **Escolha do passo 1:** update atômico (`UPDATE ... WHERE quantity >= :q`) em vez de
  `@Lock(WRITE)` pessimista — não-bloqueante, não segura a transação; motivo registrado
  (notas originais já apontavam a atômica como preferível). `StockRepository.decrement`
  (`@Modifying @Query`, `clearAutomatically/flushAutomatically`) retorna rows affected
  (1 = reservado; 0 = saldo insuficiente → `reserved=false`, contrato preservado);
  produto inexistente continua `IllegalArgumentException` → NOT_FOUND no gRPC.
  `increment` análogo para `releaseStock` (sem lost update em compensações concorrentes).
- **Migration:** `V2__stock_price_checks.sql` — `stock_quantity_check CHECK (quantity >= 0)`
  + `products_price_check CHECK (price >= 0)`. Flyway aplicou no cluster:
  "Migrating schema to version 2 - stock price checks ... now at version v2".
- **Validações:** `CatalogService.create/update` chamam `validatePrice` (preco >= 0) e
  `validateStock` (estoque >= 0) antes de persistir; `reserveStock/releaseStock` rejeitam
  quantidade <= 0.
- **Teste:** `catalog/src/test/java/com/estudo/catalog/service/CatalogStockAtomicTest.java`
  (JUnit puro + Mockito; `spring-boot-starter-test` adicionado ao `catalog/pom.xml`) —
  4 testes: (1) duas reservas concorrentes com estoque 1 → exatamente UMA passa, saldo
  final 0 (sem oversell; o mock replica o UPDATE atômico com CAS em AtomicInteger,
  regravando o resultado a cada tentativa do CAS); (2) duas liberações concorrentes →
  ambas passam, saldo 2 (sem lost update); (3)/(4) validações de preco/estoque negativos.
- **Validação:** `mvn -pl catalog test` → **4 verdes**. Deploy isolado via
  `ci/pipeline.sh catalog` (rollout OK, health UP). E2E (harness stack.sh up/down):
  **fluxo-feliz ✓ (31.5s)** e **falha-saga ✓ (1.4s)** — projeto api, 2 passed.
- **Descoberta (D-034):** tag mutável `:local` + `imagePullPolicy: IfNotPresent` → o nó
  kind reutilizou imagem em cache (jars de 16/dez) nos deploys das tasks 03/04; o E2E da
  task 03 foi rodado contra código antigo até limpar o cache (`ctr images rm` +
  `rollout restart`) e revalidar. Registrado em `discussoes.md` (D-034); tendência:
  workaround local (c) aplicado + tag imutável na task 13 (b).
- Cache Redis: `reserveStock/releaseStock` mantêm `@CacheEvict(allEntries)` (consistência
  estoque↔cache preservada).
- Related: `GrpcRetry` só retenta UNAVAILABLE (D-028 — task 12).
