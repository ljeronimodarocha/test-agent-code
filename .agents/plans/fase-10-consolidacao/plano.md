# Plano — Fase 10: Consolidação (correções pós-Fase 9)

**Fonte:** extensão do estudo além do `ROADMAP.md` §5 (Fases 0–9). Não é uma fase de
implementação de feature nova; é uma fase de **correção e consistência** dos pontos
levantados na revisão do projeto inteiro após o merge da Fase 9 (PR #1).
Escopo registrado em `.agents/docs/discussoes.md` (D-025–D-027).
**Branch:** `feature/fase-10-consolidacao` (regra 9 do `AGENTS.md`).
**Duração estimada:** 2–3 dias
**Pré-requisitos:** Fases 0–9 concluídas e mergeadas em `master` (PR #1).

## Objetivo

Corrigir a **deriva entre documentação-mestre e realidade** e os **gaps de infra/CI**
identificados na revisão, sem reabrir decisões fechadas (regra 3 do `AGENTS.md`).
Os ajustes são cirúrgicos e verificáveis; mudanças arquiteturais maiores (outbox da
saga, unificação de registry) são **registradas como questões abertas** e não
implementadas nesta fase (regra 7).

## Decisões fechadas nesta fase (ver `.agents/docs/discussoes.md` D-025–D-027)

- **D-025 — Orquestração do checkout:** os docs (`ARCHITECTURE.md` §5.3) dizem
  "cart-service chama order-service"; a realidade é que o **gateway** orquestra
  (GetCart → CreateOrder → ClearCart) e o RPC `Checkout` do cart é stub. Decisão:
  **docs passam a refletir a realidade** (gateway orquestra); o `Checkout` do cart
  permanece stub como superfície didática. Não é mudança de arquitetura — é
  alinhamento documental. (Não reabrir D-002/ADR-006: a saga continua no order.)
- **D-026 — Convenção de registry:** coexistem `estudo/<svc>:local` (manifests),
  `estudo-registry:5000` (pipeline local) e `ghcr.io/...` (CI). **Questão aberta** —
  registrado com opções; **não unificado nesta fase** (decisão de infra pendente).
- **D-027 — Outbox da saga:** `order.created` é publicado **antes do commit**
  (`OrderService.create` é `@Transactional`), com risco de evento fantasma/perdido.
  **Questão aberta** — registrada com opções; **não implementada nesta fase**
  (mudança arquitetural maior, merece ADR próprio).

## Escopo (o que esta fase corrige)

| Grupo | Correção | Task |
|---|---|---|
| CI | Workflow-alvo `main`→`master` (trigger + gate de deploy); adicionar `ui` à matrix/pipeline/affected-services | 01 |
| Docs | `README.md`, `ROADMAP.md` §4/§5/§7, `ARCHITECTURE.md` §3/§4/§5, `visao-geral.md` refletem a realidade (checkout no gateway, compose infra-only, order=Charge síncrono, `GetMe` sem rota, fases concluídas) | 02 |
| Protos | `ci/check-protos.sh` + job de CI que compara cópias de `.proto` × originais (anti-drift) | 03 |
| Código | `System.out.println`→SLF4J em payment/notification/order/cart-cleanup; `FAILED_PRECONDITION`→422 no `GrpcBridge` | 04 |
| UI | `.dockerignore`; rota catch-all 404; link ao `ProductPage` no `CatalogPage` | 05 |
| E2E | specs `ui-*` encerram port-forwards (`stack.sh down`) no `afterAll`; ampliar self-check do `cleanup.sh` | 06 |

## Fora do escopo (registrado como questão aberta — não implementar)

- Outbox da saga / publicação pós-commit (D-027).
- Unificação da convenção de registry (D-026).
- E2E no CI (requer cluster kind em runner — não viável; registrado nas notas da task 01).
- Refresh proativo na UI (critério "renova antes do 401" — registrado nas notas da task 05).
- Testes de borda no gateway / expandir contrato (fase futura de testes).

## Critérios de sucesso da fase

- [x] CI dispara em pushes para `master` e o job de deploy não é código morto (gate coerente com o default do repo).
- [x] `ui` está presente em `paths-filter`, matrix, `ci/pipeline.sh` e `ci/affected-services.sh`.
- [x] `README.md`, `ROADMAP.md`, `ARCHITECTURE.md` e `visao-geral.md` descrevem a arquitetura real (checkout no gateway, compose infra-only, Fase 9 concluída, Fase 10 declarada).
- [x] `ci/check-protos.sh` detecta drift de protos e passa no estado atual (após alinhar `monolith/` e `order/payment.proto` se necessário).
- [x] Nenhum `System.out.println` em código de serviço (payment/notification/order/cart); `FAILED_PRECONDITION` mapeia para 422 no gateway.
- [x] `ui/` builda com `.dockerignore`; tem rota 404 e `ProductPage` acessível do catálogo.
- [x] Suíte E2E browser encerra os port-forwards que abriu; `cleanup.sh` verifica orders/payments/cart/notifications além de users/products.

## Referências

- `ROADMAP.md` §5 (fases) e §7 (critérios de sucesso).
- `ARCHITECTURE.md` §3–§5 (superfície gRPC + fluxo de checkout).
- `.agents/docs/discussoes.md` D-011–D-024 (precedentes) + D-025–D-027 (esta fase).
- Revisão do projeto inteiro (relatórios de análise de backend e de UI/E2E/infra).

## Tasks

| # | Task | Depende de | Status |
|---|---|---|---|
| 01 | [CI: branch master + serviço ui](tasks/01-ci-branch-e-ui.md) | — | concluída |
| 02 | [Consistência dos docs-mestre](tasks/02-consistencia-docs.md) | 01 | concluída |
| 03 | [Anti-drift de protos](tasks/03-check-protos.md) | — | concluída |
| 04 | [Logging estruturado + mapeamento de erro do bridge](tasks/04-logging-e-bridge.md) | — | concluída |
| 05 | [Ajustes rápidos da UI](tasks/05-ui-quick-fixes.md) | — | concluída |
| 06 | [Harness E2E: teardown + self-check](tasks/06-e2e-harness.md) | 01 | concluída |