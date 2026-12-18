# Microserviços — E-commerce (estudo)

Mono-repo de estudo em **Java 21 + Spring Boot 3**, com comunicação síncrona via **gRPC** e eventos via **RabbitMQ**.

**Comece aqui:** [`AGENTS.md`](AGENTS.md) — guia do projeto, mapa da informação e regras de trabalho.

| Arquivo | Conteúdo |
|---|---|
| [`ROADMAP.md`](ROADMAP.md) | Plano mestre (fonte da verdade das decisões) |
| [`ARCHITECTURE.md`](ARCHITECTURE.md) | Arquitetura-alvo (serviços, comunicação, infra) |
| [`.agents/docs/`](.agents/docs/) | Documentação, discussões e decisões técnicas (ADRs) |
| [`.agents/plans/`](.agents/plans/) | Planos por fase, cada um com pasta `tasks/` |

## Build

Requer **JDK 21 + Maven**. As ferramentas ficam em `.tools/` (gitignored):

```bash
source .tools/env.sh   # define JAVA_HOME e PATH para o JDK/Maven locais
mvn -q compile         # compila o mono-repo (todos os módulos)
```

## Serviços (módulos)

Backend: `auth`, `catalog`, `cart`, `order`, `payment`, `notification`, `gateway` — cada um é um módulo Maven independente (ver `ARCHITECTURE.md`). Front-end: `ui/` — SPA React+Vite+TS (Fase 9) que consome o gateway via base relativa `/api`.

## UI front-end (Fase 9)

SPA **React + Vite + TypeScript** em `ui/` com área de cliente (catálogo, carrinho, checkout, pedidos, notificações) e área admin (produtos, usuários, pedidos, pagamentos). Empacotada como container nginx + manifest k8s (`k8s/ui.yaml`). Plano: [`.agents/plans/fase-9-ui-front-end/plano.md`](.agents/plans/fase-9-ui-front-end/plano.md). Decisões: D-018–D-022 / ADR-012–ADR-015.

## Testes E2E (Fases 8 e 9)

Suíte Playwright em `e2e/` (raiz) contra o cluster kind `estudo`, com **dois projetos**: `api` (API-only contra o gateway 8088) e `ui-browser` (Chromium contra a UI 18080). Cobre fluxo feliz, compensação da saga, idempotência/retry, autorização e os fluxos de browser (cliente + admin + auth). Harness em `e2e/harness/` (`stack`/`cleanup`/`failure-mode`/`payment-down`). Planos: [Fase 8](.agents/plans/fase-8-e2e-playwright/plano.md) e [Fase 9](.agents/plans/fase-9-ui-front-end/plano.md). Decisões: D-011–D-015.

## Fluxo de trabalho

Cada fase é implementada numa branch `feature/<fase>-<slug>` e integrada via MR para `master` (regra 9 do [`AGENTS.md`](AGENTS.md) / ADR-011). Decisões técnicas ficam em `.agents/docs/decisoes-tecnicas.md` (ADRs) e dúvidas/trade-offs em `.agents/docs/discussoes.md`.