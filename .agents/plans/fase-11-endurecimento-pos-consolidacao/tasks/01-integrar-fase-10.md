# Task 01 — Integrar a Fase 10 (MR empilhado no final)

**Plano:** `.agents/plans/fase-11-endurecimento-pos-consolidacao/plano.md`
**Status:** pendente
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

- [ ] MR da Fase 10 aberto e mergeado em `master`.
- [ ] CI verde no workflow da Fase 10.
- [ ] MR da Fase 11 aberto para `master` (diff = commits da Fase 11).

## Notas

- Branch da Fase 11 já cortada de `feature/fase-10-consolidacao` (HEAD no início da
  Fase 11). Após o merge da Fase 10 em `master`, o MR da Fase 11 → `master` conterá só
  os commits da Fase 11 (git resolve o base).
- `gh` ausente no ambiente local (`command not found`); sem token GitHub no env — a
  criação do MR pode exigir instalar `gh` (apt/binary) ou abrir pela web. Registrar o
  caminho usado nas Notas ao executar.
