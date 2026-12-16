# Task 01 — Scaffold do projeto E2E

**Plano:** `.agents/plans/fase-8-e2e-playwright/plano.md`
**Status:** concluída
**Dependências:** —

## Objetivo

Inicializar o projeto Playwright (API-only, sem browser) em `e2e/` na raiz do repo, com helpers de REST/dados/eventos/DB e config apontando para o gateway (8088).

## Passos

1. Criar `e2e/package.json` com `@playwright/test` (+ `bcryptjs` para o hash do ADMIN no harness). Node 26 já disponível.
2. Criar `e2e/playwright.config.ts`: API-only (sem `projects` de browser), `baseURL: http://localhost:8088`, `workers: 1` (estado compartilhado no cluster + `run-state` determinístico), timeouts adequados (checkout com saga ~4s; poll de notificação ~10s).
3. Criar `e2e/helpers/api.ts`: `APIRequestContext` via `playwright.request.newContext({ baseURL })`, helpers `register(email, password)`, `login(email, password)`, cliente com Bearer.
4. Criar `e2e/helpers/data.ts`: geração de `runId` (timestamp/uuid), e-mail único `e2e-<runId>@estudo.com`, criação de produto próprio via `POST /products` (nome `e2e-<runId>-produto-<n>`, stock conhecido).
5. Criar `e2e/helpers/events.ts`: poll assíncrono de `GET /notifications?limit=50` até `eventType` esperado com o `order_id` (timeout ~10s, retry/backoff).
6. Criar `e2e/helpers/db.ts`: asserts via `kubectl -n estudo exec deploy/postgres-<svc> -- psql` (payment: 1 linha por pedido, key única; catalog: stock; auth: users).
7. `npm install` (sem `playwright install` — API-only não baixa browser).
8. Sanity: `npx playwright test --list` (specs vazias ok) e um request a `http://localhost:8088/actuator/health` = 200.

## Critérios de aceitação

- [x] `e2e/` existe com `package.json`, `playwright.config.ts` (API-only, baseURL 8088, workers=1) e `helpers/` (api/data/events/db).
- [x] `npm install` ok; `npx playwright test --list` roda sem erro.
- [x] Helpers alcançam o gateway (health 200) via `APIRequestContext`.
- [x] Sem download de browser (API-only).

## Notas

- Superfície REST do gateway (ver `GatewayConfig` + adapters): `/auth/register`, `/auth/login`, `/products` (GET público; POST/PUT/DELETE ADMIN), `/cart`, `/orders/checkout`, `/orders`, `/orders/{id}`, `/notifications`.
- Erros na borda (`GrpcBridge.statusOf`): 401/403/400/404/409/503/500; checkout com saga falhou (IllegalStateException) → **500**.
- `register` do gateway não passa `role` → sempre USER (ver D-012 para o ADMIN via seed).
- Notificação é eventual (RabbitMQ) → poll, nunca assert síncrono.
- **Evidências (2026-12-16):** scaffold criado em `e2e/` — `package.json` (@playwright/test ^1.49.0 + bcryptjs ^3.0.2), `playwright.config.ts` (API-only, `baseURL http://localhost:8088` via `E2E_BASE_URL`, `workers: 1`, timeout 60s — cobre saga ~4s + poll ~10s), helpers `api.ts`/`data.ts`/`events.ts`/`db.ts`.
- `npm install`: 4 packages, 0 vulnerabilities; **sem browser** (`~/.cache/ms-playwright` inexistente; node_modules 19M).
- Sanity: `npx playwright test --list` exit 0 (1 test em 1 arquivo); health via port-forward (`kubectl -n estudo port-forward deploy/gateway 8088:8088`) + curl = **200** `{"status":"UP"}`; spec `specs/smoke.spec.ts` (placeholder da task) **passou** via APIRequestContext (1 passed, 357ms).
- Com `specs/` vazia, `--list` sai com exit 1 ("No tests found") → criado placeholder `specs/smoke.spec.ts` (health 200); as 4 specs do plano (tasks 04–06) serão adicionadas depois.
- `kubectl`/`kind` ficam em `.tools/bin/` (fora do PATH padrão) — `helpers/db.ts` aceita overrides `KUBECTL_BIN` e `E2E_K8S_NAMESPACE` (default `estudo`); o harness da task 02 deve configurar o PATH.
- `.gitignore` da raiz: ignorados `e2e/node_modules/`, `e2e/test-results/`, `e2e/playwright-report/`, `e2e/.playwright/`.