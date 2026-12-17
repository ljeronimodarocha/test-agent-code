# Plano — Fase 9: UI Front-end (React SPA — área cliente + área admin)

**Fonte:** extensão do estudo além do `ROADMAP.md` §5 (Fases 0–8). Justificada pela necessidade de uma interface para operar o e-commerce: área de **cliente** (catálogo, carrinho, checkout, pedidos, notificações) e área de **administração** que gerencia tudo que existe (produtos, usuários, pedidos, pagamentos). Escopo registrado em `.agents/docs/discussoes.md` (D-018–D-022).
**Branch:** `feature/fase-9-ui-front-end` (regra 9 do `AGENTS.md`).
**Duração estimada:** 4–5 dias
**Pré-requisitos:** Fases 0–8 concluídas (stack no cluster kind `estudo`, gateway 8088, suíte E2E API-only).

## Objetivo

Criar uma UI de front-end (SPA **React + Vite + TypeScript**) na pasta `ui/` que consome o **gateway (8088)** e oferece duas áreas:

- **Cliente:** catálogo, carrinho, checkout, meus pedidos, notificações, login/registro.
- **Admin:** gestão de produtos (CRUD + estoque), listagem de usuários, todos os pedidos, pagamentos.

Para isso, **estende o backend** (gateway): `POST /auth/refresh` e rotas admin `GET /admin/users`, `GET /admin/orders`, `GET /admin/payments` (novos RPCs `ListUsers`, `ListAllOrders`, `ListPayments`). A UI é implantada como **container (nginx) + manifest k8s** no cluster e validada com **E2E browser (Playwright)**.

## Decisões fechadas (ver `.agents/docs/discussoes.md` D-018–D-022 e ADR-012–ADR-015)

- **D-018 / ADR-012 — Stack:** React + Vite + TypeScript (SPA). (Não Vue; não JS puro sem build; não Next.js.)
- **D-019 / ADR-013 — Escopo admin:** estender o gateway com rotas admin (usuários, todos os pedidos, pagamentos) + novos RPCs. (Não "só endpoints existentes".)
- **D-020 / ADR-013 — Sessão:** adicionar `/auth/refresh` ao gateway (o RPC `Refresh` já existe no auth-service); a UI renova automaticamente. (Não "redirecionar ao login no 401".)
- **D-021 / ADR-014 — Runtime:** container (nginx) + manifest k8s no cluster. O dev server do Vite (proxy para 8088) é ferramenta de desenvolvimento. (Não "só dev server".)
- **D-022 / ADR-015 — Testes:** browser E2E com Playwright (reabre a escolha API-only de D-011 com novo ADR).

## Arquitetura

```
                      ┌──────────────┐
   Browser ──────────►│  UI (nginx)  │  ui/ + k8s/ui.yaml
                      │  estático + proxy /api
                      └──────┬───────┘
                             │ /api/* -> gateway:8088 (intra-cluster)
                      ┌──────▼───────┐
                      │ API Gateway  │  (existente — estendido com /auth/refresh + /admin/*)
                      └──────┬───────┘
          (serviços gRPC + RabbitMQ — inalterados)
```

- A UI chama o gateway por base **relativa `/api`**; o nginx (produção) e o proxy do Vite (dev) removem o prefixo `/api` e encaminham ao gateway (`http://gateway:8088` no cluster / `http://localhost:8088` em dev via port-forward).
- O role (`USER`/`ADMIN`) vem dos claims do access token → guard de rota por área.
- Login admin usa o seed existente (D-012): `e2e-admin@estudo.com` / `e2e-admin-password`. Registro via API sempre cria `USER`.

## Extensões do backend (pré-requisito da área admin)

| Mudança | Serviço | Descrição |
|---|---|---|
| RPC `ListUsers` | auth-service | Lista usuários (id, email, role) — sem filtro |
| RPC `ListAllOrders` | order-service | Todos os pedidos (o `ListOrders` atual filtra por `userId`) |
| RPC `ListPayments` | payment-service | Todos os pagamentos |
| Rota `POST /auth/refresh` | gateway | Chama o RPC `Refresh` (refresh_token no corpo); política PUBLIC |
| Rotas `GET /admin/users`, `/admin/orders`, `/admin/payments` | gateway | Chamam os RPCs acima; política ADMIN (fail-closed) |

- O gateway mantém **cópias dos protos** (`gateway/src/main/proto/`): atualizar `auth.proto` e `order.proto` lá e **adicionar `payment.proto`** (ausente hoje — o gateway não fala com payment diretamente).
- Novos adapters seguem o padrão existente (`AbstractRestAdapter` + `RoutePolicies` + `GrpcBridge`).

## Estrutura da UI (`ui/`)

```
ui/
├── package.json               # react, react-dom, react-router-dom, vite, typescript
├── vite.config.ts             # dev: proxy /api -> http://localhost:8088 (remove /api)
├── Dockerfile                 # multi-stage: build node -> nginx:alpine
├── nginx.conf                 # estático + proxy /api/* -> http://gateway:8088 (remove /api)
├── index.html
└── src/
    ├── main.tsx
    ├── App.tsx                # rotas + guards (publico/autenticado/admin)
    ├── api/client.ts          # wrapper fetch: Bearer + auto-refresh no 401 (single-flight)
    ├── auth/AuthContext.tsx   # login/register/logout; role dos claims do token
    ├── pages/cliente/         # catalogo, detalhe produto, carrinho, checkout, pedidos, notificacoes
    ├── pages/admin/           # produtos (CRUD), usuarios, pedidos, pagamentos
    └── styles/                # CSS mínimo (sem biblioteca pesada)
```

Rotas/páginas:
- Públicas: `/login`, `/register`.
- Cliente (autenticado): `/` (catálogo), `/products/:id`, `/cart`, `/orders`, `/orders/:id`, `/notifications`.
- Admin (role ADMIN): `/admin/products`, `/admin/users`, `/admin/orders`, `/admin/payments`.

## Execução (container + k8s)

- `ui/Dockerfile`: multi-stage (build node → nginx servindo `dist/` + proxy ao gateway).
- `k8s/ui.yaml`: Deployment (nginx) + Service (ClusterIP), resources no padrão das outras fases; imagem carregada no cluster kind (mesmo padrão das fases anteriores).
- Acesso via `kubectl port-forward` ao service da UI; a UI proxya para o gateway dentro do cluster.

## E2E browser (reabre D-011 → ADR-015)

- Estende `e2e/` com um **projeto browser** (Playwright chromium) alvo da UI implantada (port-forward).
- Cenários: fluxo feliz do cliente (login → catálogo → carrinho → checkout CONFIRMED → pedidos → notificação); admin (login → CRUD de produto → listagens de usuários/pedidos/pagamentos); auth (login inválido → erro; guard por role).
- Reusa o harness existente (`stack.sh`, `cleanup.sh` D-014, `failure-mode.sh`) + seed.

## Limitações conhecidas / notas

- **Notificações são globais** (RPC sem filtro por usuário): cliente e admin veem o mesmo histórico — comportamento atual da API, mantido. Filtro por usuário fica para fase futura.
- **Admin só existe via seed** (register cria USER) — a UI loga com o seed; não muda o register.
- **Pagamentos:** listagem via novo RPC `ListPayments`; não há rota de estorno na borda (a saga faz `Refund` internamente).
- Token access 1h / refresh 24h — a UI renova automaticamente via `/auth/refresh`.

## Tasks

| # | Task | Depende de | Status |
|---|---|---|---|
| 01 | [Extensões do backend (rotas admin + refresh)](tasks/01-extensoes-backend.md) | — | concluída |
| 02 | [Scaffold da UI (React+Vite+TS, auth, routing)](tasks/02-scaffold-ui.md) | 01 | concluída |
| 03 | [Área cliente](tasks/03-area-cliente.md) | 02 | concluída |
| 04 | [Área admin](tasks/04-area-admin.md) | 01, 03 | concluída |
| 05 | [Container + k8s](tasks/05-container-k8s.md) | 02, 03, 04 | concluída |
| 06 | [E2E browser](tasks/06-e2e-browser.md) | 05 | concluída |

## Critérios de sucesso da fase

- [x] Gateway expõe `/auth/refresh` + `/admin/users`, `/admin/orders`, `/admin/payments` (ADMIN; USER→403; sem token→401).
- [x] RPCs `ListUsers`/`ListAllOrders`/`ListPayments` funcionam ponta a ponta (gRPC + REST).
- [x] A UI (`ui/`) builda e é servida por nginx no cluster; login (USER e ADMIN) funciona via proxy.
- [x] Área cliente: catálogo → carrinho → checkout → pedido CONFIRMED → notificação visível na UI.
- [x] Área admin: CRUD de produto refletido no catálogo; listagens de usuários/pedidos/pagamentos renderizam.
- [x] Auto-refresh: sessão sobrevive à expiração do access token (renova antes do 401).
- [x] Suíte browser E2E passa (fluxo feliz cliente + admin + auth).
- [x] Cleanup de dados (`cleanup.sh`) continua funcionando com dados criados pela UI (mesma taggeação por runId).

## Referências

- `ROADMAP.md` §7 (critérios de sucesso) e §3 (serviços).
- `ARCHITECTURE.md` §3–§5 (superfície gRPC + fluxo de checkout).
- `.agents/docs/discussoes.md` D-011–D-017 (precedentes) + D-018–D-022 (esta fase).
- `.agents/docs/decisoes-tecnicas.md` ADR-005 (JWT), ADR-012–ADR-015 (esta fase).
- Fase 8 (harness E2E: `e2e/harness/`, `e2e/helpers/`) — base para o E2E browser.