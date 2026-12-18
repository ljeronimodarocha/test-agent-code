# Task 02 — Consistência dos docs-mestre

**Plano:** `.agents/plans/fase-10-consolidacao/plano.md`
**Status:** concluída
**Dependências:** 01

## Objetivo

Alinhar `README.md`, `ROADMAP.md`, `ARCHITECTURE.md` e `.agents/docs/visao-geral.md`
à arquitetura **real** do projeto (regra 5 do `AGENTS.md`), corrigindo a deriva
identificada na revisão.

## Passos

1. `README.md`:
   - Seção de E2E: deixar de dizer "API-only"; mencionar os dois projetos (api + ui-browser).
   - Mencionar a `ui/` (SPA React+Vite+TS) e o fluxo de trabalho (branch por fase + MR).
2. `ROADMAP.md`:
   - §4: clarificar que o `docker-compose.yml` sobe a **infra** (RabbitMQ + Postgres por
     serviço + Redis); os serviços/apps rodam via Kubernetes (kind) — o compose é a base da Fase 0.
   - §5: marcar a **Fase 9 como concluída** e declarar a **Fase 10 (Consolidação)**.
   - §7: ajustar o critério "docker compose up sobe tudo" para refletir a realidade (infra no compose, apps no k8s) ou assinalar o desvio.
3. `ARCHITECTURE.md`:
   - §5 passo 3: o checkout é orquestrado pelo **gateway** (GetCart → CreateOrder → ClearCart);
     o RPC `Checkout` do cart é stub (D-025).
   - §3 tabela: order-service faz **Charge síncrono gRPC** com o payment (não "consome evento").
   - §4: mesma clarificação do compose (infra-only).
   - §3/§6: `GetMe` existe no contrato auth mas não há rota `/me` no gateway (nota).
4. `visao-geral.md`:
   - Tabela do roteiro: incluir Fases 7, 8, 9 e 10.
   - Escopo: refletir k8s/CI/observabilidade (Fase 6 já foi feito) e a UI (Fase 9).

## Critérios de aceitação

- [x] `README.md` descreve E2E (api + browser) e a `ui/`.
- [x] `ROADMAP.md` §5 marca Fase 9 concluída e declara Fase 10; §4/§7 coerentes com compose infra-only.
- [x] `ARCHITECTURE.md` §5 descreve checkout no gateway; §3 ordem de payment=Charge síncrono; nota sobre `GetMe`.
- [x] `visao-geral.md` roteiro cobre Fases 0–10.
- [x] Nenhuma decisão fechada é reaberta (D-025 é alinhamento documental, não mudança de arquitetura).

## Notas

**Evidências (validado por grep nos 4 docs):**
- `README.md`: seção "UI front-end (Fase 9)"; E2E agora cita os dois projetos (`api` +
  `ui-browser`) e não mais "API-only"; nova seção "Fluxo de trabalho" (branch por fase + MR,
  regra 9 / ADR-011).
- `ROADMAP.md`: §4 compose = infra (RabbitMQ + bancos + Redis), apps no k8s (kind);
  §5 Fase 9 marcada "(concluída)" e Fase 10 declarada; §7 critérios reescritos
  (infra no compose, apps no k8s, escala por réplicas).
- `ARCHITECTURE.md`: §3 order-service = "Charge síncrono gRPC (idempotente), não consome
  evento"; nota sobre `GetMe` sem rota `/me` + checkout no gateway; §4 compose infra-only;
  §5 passo 3 = gateway orquestra (GetCart → CreateOrder → ClearCart), `Checkout` do cart é
  stub (D-025).
- `visao-geral.md`: roteiro inclui Fases 7–10; escopo reflete k8s/CI/observabilidade
  (Fase 6) e UI (Fase 9) como implementados.
- Confirmações de código: `GetMe` não tem rota no gateway (`GatewayConfig` sem `/me`);
  checkout orquestrado por `orders-checkout`/OrderAdapter. D-025 já registrado em
  `discussoes.md` — nenhuma decisão fechada reaberta (D-002/ADR-006 intactos).