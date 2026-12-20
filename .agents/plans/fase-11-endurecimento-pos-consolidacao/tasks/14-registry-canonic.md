# Task 14 — Fechar D-026: registry canônico

**Plano:** `.agents/plans/fase-11-endurecimento-pos-consolidacao/plano.md`
**Status:** pendente
**Dependências:** — (pode andar junto com a task 09)

## Objetivo

Fechar D-026 (aberto desde a Fase 10): coexistem três convenções de imagem — manifests
k8s pinam `estudo/<svc>:local` (baseline via `kind load`), `ci/pipeline.sh` publica em
`estudo-registry:5000` + `kubectl set image`, e o CI publica em
`ghcr.io/<owner>/<repo>/<svc>:<sha>`. Risco: a imagem que o CI testa/builda **não é a que
roda no kind local** (deploy no CI é pulado sem secret KUBECONFIG); `kubectl apply`
reverte para `:local`.

## Passos

1. Registrar as opções em `discussoes.md` (D-026 já aberto) + ADR:
   - (a) Unificar em **GHCR** (manifests + pipeline local apontam para ghcr.io) — um só
     registry, mas o kind precisa de egress + auth (pacotes GHCR default privados).
   - (b) Unificar em **registry local** (`estudo-registry:5000`) — simples/sem auth, mas
     o runner não alcança o kind local; publish GHCR vira só artefato.
   - (c) **Manter os três** com papéis claros (manifests=baseline local, pipeline=dev,
     CI=artefato+deploy documentado) + documentar a armadilha do `:local`.
   Tendência registrada: (c) nesta fase; unificar exige decisão de infra do kind.
2. Implementar conforme a decisão (ex.: se (a), kind puxa do GHCR com auth; se (c),
   documentar os papéis + a armadilha do `:local` nos manifests/README).
3. Validar: `ci/pipeline.sh` + `kubectl apply -f k8s/<svc>.yaml` coerentes com a
   convenção escolhida; drift CI↔cluster resolvido ou consciously registrado.

## Critérios de aceitação

- [ ] D-026 fechado com ADR (opção escolhida + motivo).
- [ ] Convenção implementada ou papéis documentados (armadilha do `:local` explícita).
- [ ] Drift CI↔cluster resolvido ou registrado como conscious gap.

## Notas

- A armadilha do `:local` já está documentada nas notas da Fase 9 (cache no node do kind,
  sem re-pull; `kubectl apply` reverte o deploy para o baseline).
- Related: task 09 (`imagePullPolicy` explícito interage com esta decisão).
