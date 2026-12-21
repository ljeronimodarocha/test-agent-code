# Plano — Fase 11: Endurecimento pós-consolidação

**Fonte:** extensão do estudo além do `ROADMAP.md` §5 (Fases 0–10, todas concluídas —
48 tasks). Fase de **corretividade, testes, infra e consistência** dos pontos levantados
na revisão do projeto inteiro após a Fase 10 (4 áreas: backend, testes/CI, UI+infra,
documentação). Escopo escolhido pelo usuário: **tudo do relatório de revisão**.
Dúvidas registradas em `.agents/docs/discussoes.md` (D-028–D-033) + decisões abertas
pré-existentes (D-026, D-027).

**Branch:** `feature/fase-11-endurecimento-pos-consolidacao` (regra 9 do `AGENTS.md`),
cortada de `feature/fase-10-consolidacao` — `master` está 9 commits atrás (Fase 10 não
mergeada); o MR da Fase 10 será tratado **no final, junto com as melhorias novas**
(opção escolhida pelo usuário: "deixar para depois").

**Duração estimada:** 1–2 semanas
**Pré-requisitos:** Fases 0–10 concluídas (tasks concluídas no repo).

## Objetivo

Corrigir os **bugs de corretividade** identificados (saga publica eventos antes do
commit, oversell de estoque, sessão da UI dessincronizada com refresh falho, checkout
do gateway não-atômico, monólito achata erros gRPC, sleep do payment dentro da
transação), preencher as **lacunas de testes** (9 dos 11 módulos sem nenhum teste Java;
contratos só cobrem o lado do order), endurecer **infra/CI** (probes k8s, CPU limits,
secrets via env, lint, secret scan, timeouts/concurrency no CI), fechar as **decisões
abertas** (D-026 registry, D-027 outbox/after-commit) e alinhar a **documentação-mestre**
com a realidade (RPCs reais, infra k8s, instruções de run).

## Decisões abertas a fechar nesta fase

- **D-027 (aberto) — publicação pós-commit da saga:** opção (b)
  `@TransactionalEventListener(AFTER_COMMIT)` como meio-termo didático (tendência);
  opção (a) outbox (tabela `order_events` já existe) fica para produção. Fecha com ADR.
- **D-026 (aberto) — registry canônico:** tendência (c) manter três convenções com papéis
  claros + documentar a armadilha do `:local`; unificar exige decisão de infra do kind.
- **D-028–D-033 (novos, registrados na planning commit):** retry em DEADLINE no
  `GrpcRetry`, escopo do monólito no CI, E2E no CI, NetworkPolicy/PDB/HPA, tokens em
  localStorage/CSP, secrets plaintext no repo. Cada um resolve na task correspondente.

## Escopo (o que esta fase corrige)

| Grupo | Correção | Task |
|---|---|---|
| Processo | Integrar a Fase 10 (MR empilhado no final — branch já cortada daqui) | 01 |
| Docs | `ARCHITECTURE.md` §3 + `ROADMAP.md` §3 (RPCs reais, cart stub), `visao-geral.md` (infra k8s), `README.md` (run local), D-001/D-007 resolvidos, árvore `AGENTS.md`, cabeçalho compose, comentário `smoke.spec.ts` | 02 |
| Corretividade | Saga publica pós-commit (D-027) + saga fora da transação; estoque atômico no catalog + `CHECK (quantity>=0)`; `clearCart` best-effort no gateway; monólito preserva código de erro gRPC; sleep do payment fora da transação + semântica FAILED | 03–06 |
| UI | `onUnauthorized` sincroniza sessão; padding base64; `ErrorBoundary`; nginx gzip/cache/security headers + CSP; trade-off localStorage registrado | 07 |
| Config | `jwt.secret=${JWT_SECRET:...}` nos 7 services + monólito; secrets plaintext registrados; `role` do register com whitelist | 08 |
| Infra k8s | liveness/readiness separados + startupProbe; CPU requests/limits; `securityContext`; `imagePullPolicy`; liveness na infra; NetworkPolicy/PDB (decidir) | 09 |
| Testes | Unitários nos 5 serviços críticos (payment idempotência/race, order saga, catalog estoque/cache, auth JWT, gateway autorização); contratos estendidos (cart→catalog, gateway→6 serviços) | 10–11 |
| E2E | `expect.poll` no lugar de sleeps; `retries: 1`; decisão retry em DEADLINE (D-028); `falha-saga` filtra por runId | 12 |
| CI | `timeout-minutes`, `concurrency`, upload de relatório, ESLint+vitest na UI, secret scan, monólito em affected-services (decidir), kubeconform em `k8s/**` | 13 |
| Registry | Fechar D-026 com ADR + implementação conforme decisão | 14 |
| Consolidação | Marcar tasks, ROADMAP/visao-geral, MRs empilhados (Fase 10 → master, Fase 11 → master) | 15 |

## Fora do escopo (registrado — não implementar)

- Outbox completo (opção (a) do D-027) — após-commit é o meio-termo; outbox fica para
  uma fase futura de produção.
- Helm/chart, HPA real, secrets management (SOPS/kustomize overlays) — decisão D-031/D-033.
- Testes de performance além do load test existente (Fase 5).
- Refatoração da duplicação `JwtAuthInterceptor`/`GrpcRetry` em módulo compartilhado
  (registrar como trade-off didático se optar por manter).

## Critérios de sucesso da fase

- [x] Nenhum serviço publica evento antes do commit da transação (D-027 fechado com ADR).
- [x] Estoque do catalog não vende além do saldo sob concorrência (teste verifica).
- [x] Sessão da UI sincroniza com falha de refresh (`onUnauthorized` ativo).
- [x] 5 serviços críticos (payment, order, catalog, auth, gateway) com testes unitários verdes no CI.
- [x] Contratos de cart→catalog e gateway→6 serviços cobertos.
- [x] Docs-mestre sem deriva (RPCs reais, infra k8s, instruções de run no README).
- [x] CI com timeouts/concurrency/lint/secret-scan; manifestos k8s validados.
- [x] D-026 e D-027 fechados com ADR; D-028–D-033 resolvidos ou registrados.
- [ ] MRs da Fase 10 e Fase 11 abertos/integrados (regra 9).

## Referências

- `ROADMAP.md` §5 (fases) e §7 (critérios de sucesso).
- `ARCHITECTURE.md` §3–§5 (superfície gRPC + fluxo de checkout).
- `.agents/docs/discussoes.md` D-026/D-027 (abertas) + D-028–D-033 (esta fase).
- Revisão do projeto inteiro (relatórios de backend, testes/CI, UI+infra e documentação).

## Tasks

| # | Task | Depende de | Status |
|---|---|---|---|
| 01 | [Integrar a Fase 10 (MR empilhado no final)](tasks/01-integrar-fase-10.md) | 15 | pendente |
| 02 | [Consistência dos docs-mestre](tasks/02-consistencia-docs.md) | — | concluída |
| 03 | [Saga: publicação pós-commit (D-027)](tasks/03-saga-pos-commit.md) | — | concluída |
| 04 | [Estoque atômico no catalog](tasks/04-estoque-atomico.md) | — | concluída |
| 05 | [Gateway checkout + erros do monólito](tasks/05-gateway-monolith-corretividade.md) | — | concluída |
| 06 | [Payment: sleep fora da transação + FAILED](tasks/06-payment-transacao.md) | — | concluída |
| 07 | [UI: sessão, robustez e nginx](tasks/07-ui-sessao-nginx.md) | — | concluída |
| 08 | [Secrets e configuração](tasks/08-secrets-config.md) | — | concluída |
| 09 | [k8s: probes, recursos e segurança](tasks/09-k8s-probes-recursos.md) | — | concluída |
| 10 | [Testes unitários dos serviços críticos](tasks/10-testes-unitarios.md) | 03, 04, 05, 06 | concluída |
| 11 | [Testes de contrato estendidos](tasks/11-testes-contrato.md) | — | concluída |
| 12 | [Flakiness do E2E (D-028)](tasks/12-e2e-flakiness.md) | 03, 05 | concluída |
| 13 | [Higiene de CI (D-029, D-030)](tasks/13-ci-higiene.md) | — | concluída |
| 14 | [Fechar D-026: registry canônico](tasks/14-registry-canonic.md) | — | concluída |
| 15 | [Consolidação da fase + MRs](tasks/15-consolidacao.md) | todas | em-andamento |
