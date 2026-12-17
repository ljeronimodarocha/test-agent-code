# Task 02 — Scaffold da UI: React + Vite + TypeScript com auth e routing

**Plano:** `.agents/plans/fase-9-ui-front-end/plano.md`
**Status:** pendente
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

- [ ] `ui/` existe com package.json/vite.config/tsconfig + estrutura src (api/auth/App/pages).
- [ ] `npm install` + `npm run build` sucesso.
- [ ] Auth context: login com ADMIN seed funciona (role ADMIN dos claims); logout limpa tokens.
- [ ] Guards: `/admin/*` exige role ADMIN; rotas autenticadas exigem token.
- [ ] Cliente de API auto-renova em 401 (validação manual ou teste unitário).

## Notas

- O access token contém o claim `role` (TokenService do auth emite sub/roles/type) — o guard lê do próprio JWT.
- Tokens em localStorage (simplicidade de estudo); trade-off XSS vs persistência — registrar em discussoes se necessário.
- O proxy de dev remove `/api` (mesma convenção do nginx da task 05).