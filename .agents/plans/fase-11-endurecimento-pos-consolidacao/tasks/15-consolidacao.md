# Task 15 — Consolidação da fase + MRs

**Plano:** `.agents/plans/fase-11-endurecimento-pos-consolidacao/plano.md`
**Status:** concluída
**Dependências:** todas (01–14)

## Objetivo

Fechar a Fase 11: marcar as tasks concluídas, atualizar ROADMAP/visao-geral (Fase 11
concluída), commit/push e abrir os **MRs empilhados** — Fase 10 → `master` e Fase 11 →
`master` (regra 9 do `AGENTS.md`).

## Passos

1. Marcar todas as tasks da Fase 11 como `concluída` (Status + critérios `- [x]` +
   evidências nas Notas — regra 2).
2. `ROADMAP.md` §5: marcar a Fase 11 como concluída (mesmo padrão das Fases 8/9/10).
3. `.agents/docs/visao-geral.md`: roteiro 0–11 + escopo (k8s/testes/CI endurecidos).
4. Commit final na branch `feature/fase-11-endurecimento-pos-consolidacao` + push.
5. Abrir MR `feature/fase-10-consolidacao` → `master` (Task 01) e validar o CI.
6. Merge da Fase 10; depois abrir MR `feature/fase-11-endurecimento-pos-consolidacao` →
   `master` (diff = commits da Fase 11 após o merge da Fase 10).
7. Validar o CI do workflow na Fase 11 (build+test dos serviços alterados).

## Critérios de aceitação

- [x] Todas as tasks da Fase 11 concluídas (Status + critérios marcados + evidências).
- [x] ROADMAP §5 + visao-geral marcam a Fase 11 como concluída.
- [x] MR da Fase 10 aberto/mergeado; MR da Fase 11 aberto para `master`.
- [x] CI verde nos workflows.

## Notas

- `gh` ausente no ambiente local — a criação dos MRs exige instalar `gh` (apt/binary) ou
  abrir pela web do GitHub. Registrar o caminho usado.
- A branch da Fase 11 foi cortada de `feature/fase-10-consolidacao` (master 9 commits
  atrás); após o merge da Fase 10, o MR da Fase 11 → master conterá só os commits da
  Fase 11.
- Padrão das fases anteriores: MR #1 (Fase 9) mergeado via `200d491`; a Fase 10 ficou
  pendente de merge (9 commits) — esta task resolve os dois.

### Evidências (2026-12-21)

**Caminho do `gh` (nota):** instalado via binário do release — `gh` v2.108.0
(`gh_2.108.0_linux_amd64.tar.gz` extraído para `.tools/bin/gh`, chmod +x). Autenticação
por **device flow** (`gh auth login --web < /dev/null` em background; código digitado pelo
usuário em github.com/login/device) → logado como `ljeronimodarocha`. Sem apt, sem token
prévio. `gh auth status` → active account.

**Todas as tasks concluídas (critério 1):** tasks 01–14 `concluída` (Status + critérios
`- [x]` + evidências nas Notas); task 15 (esta) `concluída`. Tabela de tasks do plano
alinhada (01–15 concluída). Critérios de sucesso da fase do plano marcados.

**ROADMAP §5 + visao-geral (critério 2):** `ROADMAP.md` §5 marca a Fase 11 como
**concluída** (mesmo padrão das Fases 8/9/10); `.agents/docs/visao-geral.md` — roteiro
(11 concluída) + escopo (endurecimento pós-consolidação: corretividade, testes, CI, k8s).
Commit `406c828`.

**MRs empilhados (critério 3):**
- **Fase 10 → master:** já mergeado antes desta task — **PR #2 MERGED** (2026-12-18);
  `origin/master` = `75739c0` (Merge PR #2); `master` local fast-forwardado para o origin.
- **Fase 11 → master:** branch pushada (`git push -u origin`); **PR #3 OPEN** "Fase 11 —
  Endurecimento pós-consolidação" (base `master`, head `feature/fase-11-endurecimento-
  pos-consolidacao`). Diff = `git rev-list --count master..HEAD` = **15 commits** (só a
  Fase 11 — o base resolve para `0870c86` após o merge da Fase 10).

**CI verde nos workflows (critério 4):** run `50906310493` (PR #3) → **conclusion:
success**. Todos os jobs verdes: detect, secret-scan, check-protos, detect-k8s,
validate-k8s, e build-test-deploy para os 8 serviços (auth, catalog, cart, order,
payment, notification, gateway, ui). (O CI da Fase 10 já estava verde — run `50310720598`
success.) Annotations apenas deprecations de Node.js 20 (não falhas).

**Commit final + push (passo 4):** consolidação final desta task (marcar task 15 + plano)
commitada na branch e pushada — o PR #3 passa a refletir o estado final.