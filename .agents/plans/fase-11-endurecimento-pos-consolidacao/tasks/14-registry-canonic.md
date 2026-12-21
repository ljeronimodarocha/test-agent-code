# Task 14 — Fechar D-026: registry canônico

**Plano:** `.agents/plans/fase-11-endurecimento-pos-consolidacao/plano.md`
**Status:** concluída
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

- [x] D-026 fechado com ADR (opção escolhida + motivo).
- [x] Convenção implementada ou papéis documentados (armadilha do `:local` explícita).
- [x] Drift CI↔cluster resolvido ou registrado como conscious gap.

## Notas

- A armadilha do `:local` já está documentada nas notas da Fase 9 (cache no node do kind,
  sem re-pull; `kubectl apply` reverte o deploy para o baseline).
- Related: task 09 (`imagePullPolicy` explícito interage com esta decisão).

### Evidências (2026-12-21)

**D-026 fechado com ADR (critério 1):** opção **(c) manter os três papéis**.
- ADR-018 em `.agents/docs/decisoes-tecnicas.md` ("Convenção de registry: manter os três
  papéis (fecha D-026)") — registra as três convenções, a armadilha do `:local` e a
  decisão + consequências (unificar exige decisão de infra do kind; reabrir só com novo
  ADR).
- D-026 marcado **Resolvido** em `.agents/docs/discussoes.md` (opção (c), ADR-018).

**Papéis documentados + armadilha do `:local` explícita (critério 2):** seção
"Convenção de registry e imagens (D-026 / ADR-018)" no `README.md`:
- Tabela com os três papéis: manifests = **baseline local** (`estudo-registry:5000/
  estudo/<svc>:local`); `ci/pipeline.sh` = **loop de dev** (push + `set image` com tag
  específica); CI = **artefato** (GHCR repo-scoped `:<sha>`, deploy gated no secret
  KUBECONFIG — pulado local).
- Armadilha do `:local` explícita: tag em cache no node do kind (imagePullPolicy — task
  09), não re-puxada; `kubectl apply -f k8s/<svc>.yaml` **reverte o deploy para o
  baseline `:local`** (depois de um `pipeline.sh` com tag específica, re-aplicar o
  manifesto desfaz o deploy do pipeline).
- Sem mudança de código (opção (c) é documentação) — manifests/pipeline já coerentes:
  os 8 manifests pinam `estudo-registry:5000/estudo/<svc>:local` (grep verificado);
  `pipeline.sh` publica no mesmo registry com tag configurável.

**Drift CI↔cluster registrado como conscious gap (critério 3):** o CI builda/testa/
publica o artefato **GHCR**, mas o kind local roda a imagem do **registry local**
(baseline `:local` ou tag do pipeline). O runner não alcança o kind local (sem secret
KUBECONFIG → deploy pulado, gate em master). Registrado como conscious gap no README e no
ADR-018 — não é bug; unificar exige decisão de infra do kind.

**Validação de coerência (passo 3):** `ci/pipeline.sh` (build → push
`estudo-registry:5000/estudo/<svc>:<tag>` → `kubectl set image`) + `kubectl apply -f
k8s/<svc>.yaml` (baseline `:local`) são coerentes com a convenção (c) — cada caminho tem
papel claro e a armadilha está documentada. Drift CI↔cluster consciously registrado.