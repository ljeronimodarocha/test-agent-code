# Task 06 — E2E browser com Playwright (fluxos cliente + admin)

**Plano:** `.agents/plans/fase-9-ui-front-end/plano.md`
**Status:** pendente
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

- [ ] Projeto browser configurado (chromium) + browser instalado.
- [ ] `ui-fluxo-feliz` passa (login → checkout CONFIRMED → notificação).
- [ ] `ui-admin` passa (CRUD de produto + listagens).
- [ ] `ui-auth` passa (login inválido + guard por role).
- [ ] Cleanup remove dados criados pela UI (taggeação por runId).
- [ ] Suíte completa (API + browser) passa.

## Notas

- A UI no cluster proxya para o gateway (task 05) — o teste browser atinge a UI, não o gateway direto.
- Determinismo de pagamento: failure-mode 0.0 (feliz) / 1.0 (falha), como na suíte API.
- Notificação é eventual (RabbitMQ) → poll, nunca assert síncrono.