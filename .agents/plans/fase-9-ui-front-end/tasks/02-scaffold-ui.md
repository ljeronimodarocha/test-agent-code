# Task 02 — Scaffold da UI: React + Vite + TypeScript com auth e routing

**Plano:** `.agents/plans/fase-9-ui-front-end/plano.md`
**Status:** concluída
**Dependências:** 01

## Objetivo

Inicializar `ui/` (React + Vite + TS): cliente de API com Bearer + auto-refresh, contexto de auth (login/register/logout com role dos claims), routing com guards (público/autenticado/admin) e páginas placeholder.

## Passos

1. Criar `ui/package.json` (react, react-dom, react-router-dom, vite, typescript, @types/*) + `tsconfig` + `vite.config.ts` com proxy `/api` → `http://localhost:8088` (removendo o prefixo `/api`).
2. `src/api/client.ts`: wrapper de fetch — base `/api`, injeta Bearer do contexto de auth; em 401 tenta um refresh via `POST /auth/refresh` (single-flight, evitando stamps de refresh concorrentes) e refaz a chamada uma vez; senão desloga.
3. `src/auth/AuthContext.tsx`: `login(email, password)` (POST `/auth/login`, guarda accessToken+refreshToken), `register`, `logout`; decodifica o role dos claims do access token.
4. `src/App.tsx` + routing: rotas públicas (`/login`, `/register`), autenticadas (área cliente) e admin (role ADMIN); guards redirecionam conforme o caso.
5. Páginas placeholder para cada rota (componentes com o nome da rota).
6. `npm install`; sanity: `npm run build` OK e `npm run dev` serve (proxy para gateway com port-forward).
7. Validar login com o ADMIN seed (`e2e-admin@estudo.com` / `e2e-admin-password`) via port-forward.

## Critérios de aceitação

- [x] `ui/` existe com package.json/vite.config/tsconfig + estrutura src (api/auth/App/pages).
- [x] `npm install` + `npm run build` sucesso.
- [x] Auth context: login com ADMIN seed funciona (role ADMIN dos claims); logout limpa tokens.
- [x] Guards: `/admin/*` exige role ADMIN; rotas autenticadas exigem token.
- [x] Cliente de API auto-renova em 401 (validação manual ou teste unitário).

## Notas

- O access token contém o claim `role` (TokenService do auth emite sub/roles/type) — o guard lê do próprio JWT.
- Tokens em localStorage (simplicidade de estudo); trade-off XSS vs persistência — registrar em discussoes se necessário.
- O proxy de dev remove `/api` (mesma convenção do nginx da task 05).

## Evidências (validação)

- `ui/` criado: package.json (react 18, react-dom, react-router-dom 6, vite 5, typescript 5.6), tsconfig.json + tsconfig.node.json, vite.config.ts (proxy `/api` -> `http://localhost:8088` com rewrite que remove o prefixo), index.html, src/main.tsx, src/App.tsx (rotas públicas/autenticadas/admin + guards `RequireAuth`/`RequireAdmin`), src/api/client.ts, src/auth/AuthContext.tsx, páginas placeholder (cliente: Catalog/Product/Cart/Orders/OrderDetail/Notifications; admin: Products/Users/Orders/Payments), src/styles/app.css.
- `npm install` OK; `npm run build` (tsc + vite) OK — 48 modules, dist gerado.
- `npm run dev` OK: SPA 200 em localhost:5173; proxy `/api` validado contra o gateway (port-forward 8088): `POST /api/auth/login` com seed ADMIN -> 200 (userId 2, role ADMIN, tokens); `GET /api/products` -> 200.
- Auto-refresh em 401 validado manualmente (script node contra o dev proxy): access token inválido -> 401 -> `POST /auth/refresh` (single-flight no client.ts) -> retry com novos tokens -> 200 (`GET /products` devolveu a lista). Obs.: `ApiError` usa campo explícito (não parameter property) para o script rodar com o strip-types do node.
- `AuthContext`: login/register guardam accessToken+refreshToken (client.setTokens + localStorage) e decodificam role dos claims (`decodeClaims` — base64url do payload, sem biblioteca); logout limpa tokens (setTokens(null) + setUser(null)); sessão restaurada do localStorage no mount.
- Guards: `RequireAuth` (sem user -> /login com state.from) e `RequireAdmin` (sem ADMIN -> /); rotas admin em `/admin/*`.