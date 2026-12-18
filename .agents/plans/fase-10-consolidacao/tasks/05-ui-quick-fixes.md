# Task 05 — Ajustes rápidos da UI

**Plano:** `.agents/plans/fase-10-consolidacao/plano.md`
**Status:** pendente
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

- [ ] `ui/.dockerignore` existe e exclui `node_modules`/`dist`.
- [ ] Rota catch-all renderiza uma página 404 com navegação.
- [ ] `CatalogPage` tem link para o detalhe do produto (`ProductPage`).
- [ ] `npm run build` passa.

## Notas

- **Refresh proativo** (critério da Fase 9 "renova antes do 401"): o refresh atual é
  reativo (no 401, single-flight). Proativo exigiria timer de expiração dos claims —
  registrado como questão aberta (fora do escopo desta task/fase).
- Tokens em `localStorage` (XSS-readable): aceitável para estudo; registrado nas notas
  da revisão, não corrigido aqui.
- Sem validação runtime dos payloads (`apiCall<T>` cast cego): aceitável para estudo.