# Task 15 — Consolidação da fase + MRs

**Plano:** `.agents/plans/fase-11-endurecimento-pos-consolidacao/plano.md`
**Status:** em-andamento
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

- [ ] Todas as tasks da Fase 11 concluídas (Status + critérios marcados + evidências).
- [ ] ROADMAP §5 + visao-geral marcam a Fase 11 como concluída.
- [ ] MR da Fase 10 aberto/mergeado; MR da Fase 11 aberto para `master`.
- [ ] CI verde nos workflows.

## Notas

- `gh` ausente no ambiente local — a criação dos MRs exige instalar `gh` (apt/binary) ou
  abrir pela web do GitHub. Registrar o caminho usado.
- A branch da Fase 11 foi cortada de `feature/fase-10-consolidacao` (master 9 commits
  atrás); após o merge da Fase 10, o MR da Fase 11 → master conterá só os commits da
  Fase 11.
- Padrão das fases anteriores: MR #1 (Fase 9) mergeado via `200d491`; a Fase 10 ficou
  pendente de merge (9 commits) — esta task resolve os dois.
