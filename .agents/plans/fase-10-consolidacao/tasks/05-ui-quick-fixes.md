# Task 05 — Ajustes rápidos da UI

**Plano:** `.agents/plans/fase-10-consolidacao/plano.md`
**Status:** concluída
**Dependências:** —

## Objetivo

Corrigir os gaps de UX/build da `ui/` identificados na revisão, sem mudar a stack.

## Passos

1. Criar `ui/.dockerignore` com: `node_modules`, `dist`, `.git`, `*.log`, `.port-forward.*`
   — evita inflar o contexto de build e o `COPY . .` sombrear o `npm ci`.
2. Adicionar rota **catch-all 404** em `ui/src/App.tsx` (`path="*"` → página "não encontrada"
   com link para o catálogo), evitando tela em branco em caminho desconhecido.
3. Link ao `ProductPage` no `ui/src/pages/cliente/CatalogPage.tsx`: cada linha do catálogo
   vira um link `<Link to={/products/${id}}>` (hoje a página é órfã — só reachable por URL).
4. Validar: `npm run build` em `ui/` passa (tsc + vite); sem erros de tipo.

## Critérios de aceitação

- [x] `ui/.dockerignore` existe e exclui `node_modules`/`dist`.
- [x] Rota catch-all renderiza uma página 404 com navegação.
- [x] `CatalogPage` tem link para o detalhe do produto (`ProductPage`).
- [x] `npm run build` passa.

## Notas

**Evidências (validado):**
- `ui/.dockerignore` criado (`node_modules`, `dist`, `.git`, `*.log`, `.port-forward.*`) —
  contexto de build = `ui/` (Dockerfile faz `COPY . .` após `npm ci`).
- `ui/src/pages/NotFoundPage.tsx` (novo): página "não encontrada" com `<Link to="/">` ao
  catálogo; rota `<Route path="*" element={<NotFoundPage />} />` em `App.tsx`, fora dos
  guards (vale em qualquer estado de auth).
- `CatalogPage.tsx`: nome do produto agora é `<Link to={/products/${id}}>` (a página de
  detalhe deixa de ser órfã).
- `npm run build` (tsc + vite) → exit 0, 50 módulos, sem erros de tipo.

**Questões abertas registradas (fora do escopo desta task/fase):**
- **Refresh proativo** (critério da Fase 9 "renova antes do 401"): o refresh atual é
  reativo (no 401, single-flight). Proativo exigiria timer de expiração dos claims.
- Tokens em `localStorage` (XSS-readable): aceitável para estudo; não corrigido aqui.
- Sem validação runtime dos payloads (`apiCall<T>` cast cego): aceitável para estudo.