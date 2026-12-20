# Task 10 — Testes unitários dos serviços críticos

**Plano:** `.agents/plans/fase-11-endurecimento-pos-consolidacao/plano.md`
**Status:** pendente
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

- [ ] `src/test` existe nos 5 serviços (payment, order, catalog, auth, gateway).
- [ ] Idempotência do payment coberta (mesma key, keys distintas, race).
- [ ] Saga do order coberta (confirmar/cancelar + pós-commit).
- [ ] `mvn test` verde nos 5 módulos; CI não-vazio para esses serviços.

## Notas

- Padrão existente a seguir: `order/src/test/java/com/estudo/order/contract/` (fake
  localhost + assert de descritor `.proto`) e `jwt-lab/src/test` (LabScenariosTest).
- Related: task 11 (contratos estendidos) e task 12 (E2E flakiness).
