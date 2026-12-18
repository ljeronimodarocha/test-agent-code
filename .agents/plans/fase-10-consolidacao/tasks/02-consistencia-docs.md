# Task 02 — Consistência dos docs-mestre

**Plano:** `.agents/plans/fase-10-consolidacao/plano.md`
**Status:** em-andamento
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

- [ ] `README.md` descreve E2E (api + browser) e a `ui/`.
- [ ] `ROADMAP.md` §5 marca Fase 9 concluída e declara Fase 10; §4/§7 coerentes com compose infra-only.
- [ ] `ARCHITECTURE.md` §5 descreve checkout no gateway; §3 ordem de payment=Charge síncrono; nota sobre `GetMe`.
- [ ] `visao-geral.md` roteiro cobre Fases 0–10.
- [ ] Nenhuma decisão fechada é reaberta (D-025 é alinhamento documental, não mudança de arquitetura).

## Notas

- D-025 (checkout no gateway) já registrado em `discussoes.md` — esta task só reflete no doc.
- Não reabrir D-002/ADR-006 (saga no order-service permanece).