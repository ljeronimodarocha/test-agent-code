# Task 01 — Integrar a Fase 10 (MR empilhado no final)

**Plano:** `.agents/plans/fase-11-endurecimento-pos-consolidacao/plano.md`
**Status:** concluída
**Dependências:** 15 (executada no final, junto com a consolidação)

## Objetivo

Integrar a Fase 10 em `master` via MR empilhado: a branch
`feature/fase-10-consolidacao` está 9 commits à frente de `master` e foi o corte da
branch da Fase 11. O usuário optou por **tratar o MR junto com as melhorias novas**
(no final da Fase 11), não agora.

## Passos

1. Confirmar que `feature/fase-10-consolidacao` está pushada e igual ao origin.
2. Abrir MR `feature/fase-10-consolidacao` → `master` (requer `gh` ou web; `gh` não está
   instalado no ambiente — verificar alternativa antes de executar).
3. Validar o CI do workflow (`ci-per-service.yml`) no MR.
4. Merge do MR da Fase 10 em `master`.
5. Abrir MR `feature/fase-11-endurecimento-pos-consolidacao` → `master` (após o merge da
   Fase 10, o diff passa a conter só os commits da Fase 11).

## Critérios de aceitação

- [x] MR da Fase 10 aberto e mergeado em `master`.
- [x] CI verde no workflow da Fase 10.
- [x] MR da Fase 11 aberto para `master` (diff = commits da Fase 11).

## Notas

- Branch da Fase 11 já cortada de `feature/fase-10-consolidacao` (HEAD no início da
  Fase 11). Após o merge da Fase 10 em `master`, o MR da Fase 11 → `master` conterá só
  os commits da Fase 11 (git resolve o base).
- `gh` ausente no ambiente local (`command not found`); sem token GitHub no env — a
  criação do MR pode exigir instalar `gh` (apt/binary) ou abrir pela web. Registrar o
  caminho usado nas Notas ao executar.

### Evidências (2026-12-21)

**Caminho usado:** instalação do `gh` via binário do release (v2.108.0,
`gh_2.108.0_linux_amd64.tar.gz` → `.tools/bin/gh`) + autenticação por device flow
(`gh auth login --web`, código digitado pelo usuário em github.com/login/device;
logado como `ljeronimodarocha`). Sem apt, sem token prévio.

**MR da Fase 10 aberto e mergeado (critério 1):** já estava done antes desta task —
`gh pr list` mostra **PR #2 "Feature/fase 10 consolidacao" MERGED** (2026-12-18).
`origin/master` = `75739c0` ("Merge pull request #2 from feature/fase-10-consolidacao");
`git merge-base --is-ancestor 0870c86 origin/master` → **YES** (a Fase 10 está no master).
O `master` local estava stale (10 commits atrás do origin) e foi fast-forwardado
(`git branch -f master origin/master`).

**CI verde no workflow da Fase 10 (critério 2):** `gh run list --branch
feature/fase-10-consolidacao` → run `50310720598` (2026-12-18T14:01:29Z) **completed/
success** (1m28s). O run anterior (`50307718390`, failure) era o do publish GHCR negado
(run #5), corrigido pelo caminho repo-scoped — o run final é verde.

**MR da Fase 11 aberto para `master` (critério 3):** branch
`feature/fase-11-endurecimento-pos-consolidacao` pushada (`git push -u origin`);
**PR #3 "Fase 11 — Endurecimento pós-consolidação" OPEN** (base `master`, head
`feature/fase-11-endurecimento-pos-consolidacao`). Diff = `git rev-list --count
master..HEAD` = **15 commits** (somente a Fase 11 — a Fase 10 já está no master via PR
#2, então o base do git resolve para `0870c86` e o diff contém só os commits da Fase 11).
CI do PR #3 em andamento (run `50906310493`).