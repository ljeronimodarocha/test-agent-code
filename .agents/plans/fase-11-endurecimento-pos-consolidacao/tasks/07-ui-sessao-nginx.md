# Task 07 — UI: sessão, robustez e nginx

**Plano:** `.agents/plans/fase-11-endurecimento-pos-consolidacao/plano.md`
**Status:** concluída
**Dependências:** —

## Objetivo

Corrigir a dessincronização da sessão: `onUnauthorized` do `client.ts` é **código morto**
(nenhum chamador passa callback) — quando o refresh falha (401 duplo), os tokens são
limpos mas o estado `user` do AuthContext persiste e os guards seguem exibindo a UI
"autenticada" sem tokens. Mais robustez (padding base64, ErrorBoundary) e headers no
nginx (gzip/cache/security/CSP).

## Passos

1. `ui/src/api/client.ts:121,143` + `AuthContext.tsx:58-79`: registrar
   `onUnauthorized={() => setUser(null)}` (ou evento/assinatura no client) para derrubar
   a sessão de verdade quando o refresh falha.
2. `client.ts:56` (`decodeClaims`): padding de base64url antes do `atob`
   (`"=".slice((len+3)%4)`) — hoje payload sem múltiplo de 4 cai no catch → sessão
   perdida silenciosamente.
3. `AuthContext.tsx:46`: validar `Number(claims.sub)` (não numérico → erro visível, não
   `NaN` silencioso).
4. `ErrorBoundary` em volta de `<App/>` (`ui/src/main.tsx:8-15`) — erro de render fora de
   try/catch derruba a SPA sem fallback hoje.
5. `ui/nginx.conf:4-19`: gzip, `Cache-Control` (`/assets/` immutable — Vite hashed;
   `index.html` no-cache), security headers (`X-Content-Type-Options`, `X-Frame-Options`,
   `Referrer-Policy`), `server_tokens off`, `proxy_set_header X-Forwarded-For/Proto` no
   bloco `/api/`. CSP via nginx (registrar trade-off tokens localStorage — D-032).
6. Teste unitário (vitest) do single-flight de refresh (`client.ts:64-91`) — integra com
   a task 13 (lint/testes na UI).

## Critérios de aceitação

- [x] Refresh falho derruba a sessão (guards re-renderizam para login).
- [x] `decodeClaims` com padding; `sub` validado.
- [x] ErrorBoundary presente; build (`tsc+vite`) OK.
- [x] nginx com gzip/cache/security headers/CSP; proxy com X-Forwarded-*.

## Notas

**Evidências (validado):**
- **Passo 1 (sessao derruba de verdade):** em `ui/src/api/client.ts` adicionei um mecanismo
  de ouvintes — `subscribeUnauthorized(listener)` + `notifyUnauthorized()` (lista de
  callbacks). No 401-sem-refresh, `apiCall` agora chama `notifyUnauthorized()` (alem do
  `onUnauthorized?.()` existente). Em `ui/src/auth/AuthContext.tsx`, o `AuthProvider`
  assina via `useEffect(() => subscribeUnauthorized(() => setUser(null)), [])` — quando o
  refresh falha, `setUser(null)` derruba a sessao e os guards (RequireAuth/RequireAdmin)
  re-renderizam para /login. Antes, `onUnauthorized` era codigo morto (nenhum chamador
  passava callback) e o estado `user` persistia sem tokens.
- **Passo 2 (decodeClaims padding):** `client.ts` faz o padding de base64url ANTES do atob
  (`"=".repeat((4 - (len % 4)) % 4)` — 0, 2 ou 1 chars de "="). A formula da task
  (`"=".slice((len+3)%4)`) era imprecisa (slice num string de 1 char nunca dao 2 pads);
  usei a formula correta. Payloads sem multiplo de 4 nao caem mais no catch.
- **Passo 3 (sub validado):** `AuthContext.userFromTokens` valida `Number(claims.sub)` —
  `Number.isNaN(userId)` → retorna null (sessao invalida) em vez de NaN silencioso.
- **Passo 4 (ErrorBoundary):** novo `ui/src/components/ErrorBoundary.tsx` (class component
  com getDerivedStateFromError/componentDidCatch + fallback com reload, estilos inline
  self-contained). `main.tsx` envolve `<App/>` com o ErrorBoundary.
- **Passo 5 (nginx):** `ui/nginx.conf` endurecido — `server_tokens off`; gzip (text/css/js/json);
  security headers (X-Content-Type-Options nosniff, X-Frame-Options SAMEORIGIN,
  Referrer-Policy strict-origin-when-cross-origin); CSP minima (`default-src 'self';
  script-src 'self'; style-src 'self'; img-src 'self' data:; connect-src 'self';
  frame-ancestors 'self'` — segura pois a SPA nao tem inline, verificado); cache:
  `/assets/` immutable 1 ano + `index.html` no-cache (repetindo os headers de seguranca nos
  locations que usam add_header proprio — regra de heranca do nginx); proxy `/api/` com
  X-Forwarded-For/X-Forwarded-Proto. D-032 atualizado para **Resolvido** (opcao (a)).
- **Passo 6 (teste unitario):** `ui/src/api/client.test.ts` (vitest 2.1.9 instalado —
  vitest 5.x exigiria vite 6+; o projeto esta em vite 5.4.21, entao vitest@2). **2 testes
  verdes:** (1) duas chamadas concorrentes com 401 disparam UM refresh (single-flight,
  `refreshCalls===1`); (2) refresh falho limpa os tokens (`getTokens()===null`) e avisa o
  ouvinte (`notified===1`). Script `test` adicionado ao `ui/package.json`. Integra com a
  task 13 (que monta a infra completa de vitest/ESLint/@testing-library na UI).
- **Validacao:** `npm run build` (tsc + vite) OK — 51 modules, sem erros de tipo (o arquivo
  de teste compila). Deploy isolado via `ci/pipeline.sh ui` (health 200; D-034 aplicado —
  cache do no limpo + restart; assets do pod `index-BRZBFPU7.js`/`index-DbUVpe1z.css`
  batem com o build local). Headers do nginx verificados via port-forward: root tem
  `Cache-Control: no-cache` + todos os security headers + CSP; `/assets/` tem
  `Cache-Control: public, immutable` + Expires 1 ano + `Content-Encoding: gzip`. E2E
  browser (ui-browser project): **ui-fluxo-feliz ✓ (1.8s)** — o fluxo cliente funciona com
  o client.ts novo + nginx.
- Related: D-020/ADR-013 (renovacao automatica); D-032 (Resolvido, opcao (a)); D-022 (E2E
  browser). Integra com a task 13 (vitest/ESLint na UI).
