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

## Rodar a stack localmente

Requer **Docker + kind + kubectl** (além de JDK 21 + Maven para o build). Os serviços/apps
rodam no **Kubernetes (kind)**; o `docker-compose.yml` é **infra-only** (RabbitMQ +
Postgres por serviço + Redis) e não sobe os apps.

```bash
# 1. Cluster kind (nome `estudo`) — reusar um cluster existente se já estiver de pé
kind cluster create estudio

# 2. Infra via docker compose (RabbitMQ + Postgres por serviço + Redis)
docker compose up -d

# 3. Manifestos dos serviços (apps no cluster)
kubectl apply -f k8s/

# 4. Build + teste + imagem + deploy isolado de um serviço
source .tools/env.sh
ci/pipeline.sh catalog          # build/testa/deploya o catalog com tag "local"
```

Ver `ARCHITECTURE.md` §4 (infra) e `ci/pipeline.sh` (pipeline por serviço).

## Convenção de registry e imagens (D-026 / ADR-018)

Coexistem **papéis claros** de imagem — **não unificados** nesta fase (ver ADR-018;
unificar exige decisão de infra do kind e merece plano próprio):

| Caminho | Registry / tag | Papel |
|---|---|---|
| `kubectl apply -f k8s/` (manifests) | `estudo-registry:5000/estudo/<svc>:local` | **Baseline local** — estado conhecido bom |
| `ci/pipeline.sh <svc> [tag]` | build → push `estudo-registry:5000/estudo/<svc>:<tag>` → `kubectl set image` | **Loop de dev** — iteração local |
| CI (GitHub Actions) | build/test → push `ghcr.io/<owner>/<repo>/<svc>:<sha>` | **Artefato** — deploy gated no secret `KUBECONFIG` (pulado local) |

**Armadilha do `:local`:** a tag `:local` fica em cache no node do kind e **não é
re-puxada** (`imagePullPolicy` — task 09). `kubectl apply -f k8s/<svc>.yaml` **reverte o
deploy para o baseline `:local`** — logo, depois de `ci/pipeline.sh` (que faz `set image`
para um tag específico), re-aplicar o manifesto desfaz o deploy do pipeline.

**Drift CI↔cluster (conscious gap — registrado):** o CI builda/testa/publica a imagem
**GHCR** (artefato), mas o kind local roda a imagem do **registry local** (baseline
`:local` ou a tag do `pipeline.sh`). O runner não alcança o kind local (sem secret
`KUBECONFIG` → deploy pulado), então a imagem que o CI testa **não é a que roda no kind
local**. Isso é conscious gap (ADR-018), não um bug.

## Serviços (módulos)

Backend: `auth`, `catalog`, `cart`, `order`, `payment`, `notification`, `gateway` — cada um é um módulo Maven independente (ver `ARCHITECTURE.md`). Front-end: `ui/` — SPA React+Vite+TS (Fase 9) que consome o gateway via base relativa `/api`.

## UI front-end (Fase 9)

SPA **React + Vite + TypeScript** em `ui/` com área de cliente (catálogo, carrinho, checkout, pedidos, notificações) e área admin (produtos, usuários, pedidos, pagamentos). Empacotada como container nginx + manifest k8s (`k8s/ui.yaml`). Plano: [`.agents/plans/fase-9-ui-front-end/plano.md`](.agents/plans/fase-9-ui-front-end/plano.md). Decisões: D-018–D-022 / ADR-012–ADR-015.

## Testes E2E (Fases 8 e 9)

Suíte Playwright em `e2e/` (raiz) contra o cluster kind `estudo`, com **dois projetos**: `api` (API-only contra o gateway 8088) e `ui-browser` (Chromium contra a UI 18080). Cobre fluxo feliz, compensação da saga, idempotência/retry, autorização e os fluxos de browser (cliente + admin + auth). Harness em `e2e/harness/` (`stack`/`cleanup`/`failure-mode`/`payment-down`). Planos: [Fase 8](.agents/plans/fase-8-e2e-playwright/plano.md) e [Fase 9](.agents/plans/fase-9-ui-front-end/plano.md). Decisões: D-011–D-015.

```bash
e2e/harness/stack.sh up          # verifica cluster, seed ADMIN, port-forwards gateway+UI + health 200
npx playwright test              # roda os projetos `api` e `ui-browser`
e2e/harness/stack.sh down        # cleanup + encerra os port-forwards + restaura estado
```

## Fluxo de trabalho

Cada fase é implementada numa branch `feature/<fase>-<slug>` e integrada via MR para `master` (regra 9 do [`AGENTS.md`](AGENTS.md) / ADR-011). Decisões técnicas ficam em `.agents/docs/decisoes-tecnicas.md` (ADRs) e dúvidas/trade-offs em `.agents/docs/discussoes.md`.