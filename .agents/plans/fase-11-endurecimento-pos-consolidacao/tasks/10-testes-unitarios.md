# Task 10 — Testes unitários dos serviços críticos

**Plano:** `.agents/plans/fase-11-endurecimento-pos-consolidacao/plano.md`
**Status:** concluída
**Dependências:** 03, 04, 05, 06 (testa o comportamento novo das correções)

## Objetivo

Preencher a maior lacuna estrutural: **9 dos 11 módulos não têm nenhum teste Java** (só
`order` tem 3 contratos + `jwt-lab` tem 5). O gate de CI é, na prática, só compilação
para 8 serviços. Adicionar testes unitários nos 5 serviços críticos, testando a lógica de
domínio (mocks; testcontainers só onde DB é essencial).

## Passos

1. **payment** (prioridade — fecha a lacuna da task fase-5/03, que foi marcada concluída
   com evidência só de E2E): idempotência — mesma key → mesma cobrança; keys distintas →
   cobranças distintas; **race** (duas chamadas simultâneas com a mesma key → constraint
   UNIQUE sob race). `PaymentService.chargeOnce`/`findByIdempotencyKey`.
2. **order**: saga/compensação (mocks de catalog/payment stubs) — ReserveStock→Charge→
   confirmar/cancelar; publicação pós-commit (integra com task 03).
3. **catalog**: estoque atômico (task 04) + cache (invalidação após reserve).
4. **auth**: JWT (emissão/validação, roles, refresh com `type` check, bcrypt + fallback
   SHA-256 de usuários migrados).
5. **gateway**: autorização por rota (`RoutePolicies.of` fail-closed, `statusOf`,
   `validateBearer`).
6. Estratégia: mocks para lógica de domínio; testcontainers só onde DB é essencial
   (avoidar dependência de Docker no CI). `mvn test` verde nos 5 módulos.

## Critérios de aceitação

- [x] `src/test` existe nos 5 serviços (payment, order, catalog, auth, gateway).
- [x] Idempotência do payment coberta (mesma key, keys distintas, race).
- [x] Saga do order coberta (confirmar/cancelar + pós-commit).
- [x] `mvn test` verde nos 5 módulos; CI não-vazio para esses serviços.

## Notas

- Padrão existente a seguir: `order/src/test/java/com/estudo/order/contract/` (fake
  localhost + assert de descritor `.proto`) e `jwt-lab/src/test` (LabScenariosTest).
- Related: task 11 (contratos estendidos) e task 12 (E2E flakiness).

### Evidências (2026-12-20)

**O que já existia (mantido):**
- payment: `PaymentServiceTest` — mesma key → mesma cobrança, keys distintas → cobranças
  distintas, race (UNIQUE), FAILED terminal (D-035). Critério 2 atendido.
- order: `OrderServicePostCommitTest` (saga confirmar/cancelar + publicação pós-commit,
  task 03) + 3 testes de contrato. Critério 3 atendido.
- catalog: `CatalogStockAtomicTest` (estoque atômico, task 04).

**O que foi adicionado (critério 1):**
- `auth/pom.xml` + `gateway/pom.xml`: `spring-boot-starter-test` (escopo test).
- `auth/src/test/java/com/estudo/auth/security/TokenServiceTest` (5 testes): type
  access/refresh distinto, claims (subject/email/role), round-trip verify, segredo errado
  rejeitado (JwtException), expiração no passado rejeitada (ExpiredJwtException).
- `auth/src/test/java/com/estudo/auth/service/AuthServiceTest` (13 testes): normalizeRole
  whitelist (`admin`→ADMIN, `SUPERUSER`→USER, vazio→USER), email duplicado, login bcrypt
  + fallback SHA-256 (usuários migrados do monólito), senha errada/email desconhecido,
  refresh com type-check, getMe com type-check + usuário inexistente. Mockito puro.
- `gateway/src/test/java/com/estudo/gateway/security/RoutePoliciesTest` (6 testes):
  fail-closed (rota desconhecida/null → AUTHENTICATED), rotas públicas (auth + leituras de
  produto), escritas de produto ADMIN, cart/orders/notifications AUTHENTICATED, admin ADMIN.
- `gateway/src/test/java/com/estudo/gateway/security/TokenServiceTest` (4 testes): verify
  devolve claims, userId extrai subject, segredo errado rejeitado, expiração rejeitada.
- `catalog/src/test/java/com/estudo/catalog/config/CatalogCacheTest` (3 testes): key
  generator da listagem paginada (page/size + defaults). Invalidação `@CacheEvict` é AOP
  (requer contexto Spring) e já é exercida nos E2E.

**Correção de comportamento revelada por teste:** `RoutePolicies.of(null)` lançava NPE
(`Map.ofEntries` não aceita chave null). Tornado null-safe → AUTHENTICATED (fail-closed
completo, intenção já documentada).

**Critério 4 — `mvn test` verde nos 5 módulos + CI não-vazio:**
- `mvn -pl payment,order,catalog,auth,gateway test` → **BUILD SUCCESS**; totals:
  auth 18, catalog 7, order 13, payment 4, gateway 10 = **52 testes, 0 falhas**.
- CI: `.github/workflows/ci-per-service.yml` já filtra `auth/**` e `gateway/**` (e todos os
  outros serviços) e o passo "Build + test" roda `mvn package` (que executa os testes),
  portanto o gate não é mais só compilação para auth/gateway. Critério atendido sem
  mudança no workflow.

**Total de testes Java no repositório:** 52 (antes desta task: 21 em order/payment/catalog
+ 5 em jwt-lab).