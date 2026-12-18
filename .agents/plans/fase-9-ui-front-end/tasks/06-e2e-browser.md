# Task 06 — E2E browser com Playwright (fluxos cliente + admin)

**Plano:** `.agents/plans/fase-9-ui-front-end/plano.md`
**Status:** concluída
**Dependências:** 05

## Objetivo

Estender `e2e/` com um projeto browser (Playwright chromium) alvo da UI implantada: fluxo feliz do cliente, gestão do admin e auth/guards. Reabre D-011 (API-only) → ADR-015.

## Passos

1. Adicionar projeto browser ao `e2e/playwright.config.ts` (chromium; baseURL via `E2E_UI_URL`, default = port-forward da UI).
2. `npx playwright install chromium` (download do browser).
3. Harness: estender `stack.sh` (ou novo helper) para port-forward do service da UI; reusar `cleanup.sh`/`failure-mode.sh`.
4. Spec `ui-fluxo-feliz.spec.ts`: login USER → catálogo → adicionar ao carrinho → checkout → CONFIRMED → detalhe do pedido → notificação (poll).
5. Spec `ui-admin.spec.ts`: login ADMIN → criar produto (aparece no catálogo) → editar/excluir → listagens de usuários/pedidos/pagamentos renderizam.
6. Spec `ui-auth.spec.ts`: login inválido → mensagem de erro; USER acessando `/admin` → redireciona; (opcional) renovação de sessão.
7. Rodar a suíte: specs browser + specs API existentes passam juntas.

## Critérios de aceitação

- [x] Projeto browser configurado (chromium) + browser instalado.
- [x] `ui-fluxo-feliz` passa (login → checkout CONFIRMED → notificação).
- [x] `ui-admin` passa (CRUD de produto + listagens).
- [x] `ui-auth` passa (login inválido + guard por role).
- [x] Cleanup remove dados criados pela UI (taggeação por runId).
- [x] Suíte completa (API + browser) passa.

## Notas

- A UI no cluster proxya para o gateway (task 05) — o teste browser atinge a UI, não o gateway direto.
- Determinismo de pagamento: failure-mode 0.0 (feliz) / 1.0 (falha), como na suíte API.
- Notificação é eventual (RabbitMQ) → poll, nunca assert síncrono.
- `testMatch` dos projects casa com o caminho relativo QUE INCLUI o prefixo `specs/` (o nome exibido é `specs/ui-*.spec.ts`): api = `/^(?!.*\/ui-).*\.spec\.ts$/`, ui-browser = `/\/ui-.*\.spec\.ts$/`.
- Guard por reload: o `AuthContext` restaura a sessão com inicialização lazy (antes da primeira render) — sem flicker para /login em reload de rota protegida.
- O `from` do login (history.state) sobrevive a reloads — o login pode cair em rota diferente do `/` (observado no ui-auth: redirect do step 2 gravou `from=/cart`). O spec não assume landing em `/`.

## Evidências (validação)

- `e2e/playwright.config.ts`: 2 projects — `api` (specs Fase 8, baseURL E2E_BASE_URL ?? 8088) e `ui-browser` (specs `ui-*`, chromium default, baseURL E2E_UI_URL ?? 18080).
- `npx playwright install chromium` OK (chromium-headless-shell 1259).
- `e2e/harness/stack.sh`: + deployment `ui` na lista (16), + port-forward svc/ui 18080→80 (PID file `.ui-port-forward.pid`, log `.ui-port-forward.log`), wait da UI 200; `down` encerra os dois port-forwards. `.gitignore` atualizado.
- Specs browser: `ui-fluxo-feliz.spec.ts` (login USER na UI → catálogo → add qtd 2 → checkout com retry (Recarregar limpa erro) → CONFIRMED no detalhe → badge em /orders → poll de notificação via td.payload `"order_id":<id>,`), `ui-admin.spec.ts` (login ADMIN seed → criar/editar/excluir produto via formulário → reflete no catálogo → listagens users/orders/payments), `ui-auth.spec.ts` (login inválido → .error; /cart sem sessão → /login; USER → /admin/users redireciona ao catálogo).
- Specs UI usam `stack.sh up RUN_ID` no beforeAll (port-forwards + seed + baseline) e `cleanup.sh RUN_ID` no afterAll (dados taggeados por runId — e-mail `e2e-<runId>@` e produtos `e2e-<runId>-produto-<n>`, mesma taggeação D-014).
- Suíte completa: **8 passed (3.7m)** — 5 API (Fase 8) + 3 browser (Fase 9).
- Correções de UI durante a validação: CartPage `load` limpa o erro (Recarregar habilita retry do checkout); AuthContext com inicialização lazy da sessão.