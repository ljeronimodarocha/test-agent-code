# Task 07 — UI: sessão, robustez e nginx

**Plano:** `.agents/plans/fase-11-endurecimento-pos-consolidacao/plano.md`
**Status:** pendente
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

- [ ] Refresh falho derruba a sessão (guards re-renderizam para login).
- [ ] `decodeClaims` com padding; `sub` validado.
- [ ] ErrorBoundary presente; build (`tsc+vite`) OK.
- [ ] nginx com gzip/cache/security headers/CSP; proxy com X-Forwarded-*.

## Notas

- Tokens em localStorage (access+refresh) = risco XSS — trade-off registrado em D-032
  (CSP mínimo via nginx; cookie httpOnly para refresh fica para fase futura).
- Single-flight de refresh já implementado corretamente (`client.ts:64-91`) — merece
  teste unitário (task 13).
