# Task 06 — Harness E2E: teardown + self-check

**Plano:** `.agents/plans/fase-10-consolidacao/plano.md`
**Status:** concluída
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

- [x] As 3 specs `ui-*` encerram os port-forwards no `afterAll` (teardown).
- [x] `cleanup.sh` self-check cobre orders/payments/cart/notifications (não só users/products).
- [x] `bash -n` passa nos scripts alterados.
- [x] (Se cluster disponível) suíte ui-browser sobe e derruba sem residência.

## Notas

**Evidências (validado, cluster `estudo` de pé):**
- `afterAll` das 3 specs ui trocou `cleanup.sh` (+`failure-mode.sh revert` no
  fluxo-feliz) por `stack.sh down <runId>` — que engloba cleanup + encerra os
  port-forwards gateway/UI + `failure-mode.sh revert` + `payment-down.sh up`.
- Suíte real: `npx playwright test specs/ui-auth.spec.ts` → 1 passed; depois
  `specs/ui-admin.spec.ts specs/ui-fluxo-feliz.spec.ts` → 2 passed (1.4m).
- Teardown verificado pós-run: pid files removidos, nenhum processo
  port-forward vivo, `PAYMENT_GATEWAY_FAILURE_RATE` removido do deployment
  payment (revert aplicado), payment replicas=1 ready=1.
- Self-check ampliado: teste de ciclo completo com dados sintéticos taggeados
  (user/product/stock/order/items/events/cart/items/payment/notification nos 6
  bancos) → `cleanup.sh` removeu tudo e o self-check passou; verificação
  independente confirmou residual 0 em todos os bancos. Predicados do
  notifications testados contra o payload real (`OrderEventPublisher`:
  `order_id` é `long` → número JSON, sempre seguido de `,`): match em
  primeiro/meio/último campo; sem falso-positivo de prefixo (59 vs 591).
- `bash -n` OK em `cleanup.sh` e `stack.sh`; `npx playwright test --list`
  parseia as 3 specs alteradas.

**Assimetria mantida (registrada na revisão):** specs **api** pressupõem
`stack.sh up` manual e continuam com `cleanup.sh` + `failure-mode.sh revert`
no afterAll — fora do escopo desta task (mexer nos 4 specs api ampliaria o
risco sem ganho para o problema de vazamento de port-forward, que só existe
nos specs browser).

- O `cleanup.sh` já captura ids antes dos deletes (corrige a ordem FK); o self-check
  ampliado só confirma o resultado.