# Task 06 — Harness E2E: teardown + self-check

**Plano:** `.agents/plans/fase-10-consolidacao/plano.md`
**Status:** pendente
**Dependências:** 01

## Objetivo

Tornar o harness E2E mais self-contained: as specs browser encerram os port-forwards
que abriram, e o `cleanup.sh` verifica a limpeza de orders/payments/cart/notifications
(além de users/products).

## Passos

1. Nas specs `ui-*.spec.ts` (`ui-fluxo-feliz`, `ui-admin`, `ui-auth`): o `beforeAll` já
   chama `stack.sh up <runId>`; adicionar `afterAll` que chama `stack.sh down <runId>`
   (ou um helper `harness teardown`) para encerrar os port-forwards e reverter
   failure-rate/scale do payment — evitando vazamento de port-forward entre runs.
   - Alternativa mínima: extrair um helper `e2e/harness/teardown.sh` e chamá-lo no
     `afterAll` das 3 specs.
2. Ampliar o self-check do `e2e/harness/cleanup.sh`: além de contar users+products (hoje),
   verificar que orders, payments, carts e notifications do runId foram removidos
   (contagem = 0), reportando residual se > 0.
3. Validar: `bash -n` nos scripts; se houver cluster `estudo` de pé, rodar
   `npx playwright test specs/ui-auth.spec.ts` (ou `npm test` do projeto ui-browser) e
   confirmar que sobe/derruba limpo; senão, validar por inspeção + `bash -n`.

## Critérios de aceitação

- [ ] As 3 specs `ui-*` encerram os port-forwards no `afterAll` (teardown).
- [ ] `cleanup.sh` self-check cobre orders/payments/cart/notifications (não só users/products).
- [ ] `bash -n` passa nos scripts alterados.
- [ ] (Se cluster disponível) suíte ui-browser sobe e derruba sem residência.

## Notas

- As specs **api** pressupõem `stack.sh up` manual (assimetria registrada na revisão).
  Não inverter agora (mexer nos 4 specs api amplia o escopo); registrado nas Notas.
- O `cleanup.sh` já captura ids antes dos deletes (corrige a ordem FK); o self-check
  ampliado só confirma o resultado.