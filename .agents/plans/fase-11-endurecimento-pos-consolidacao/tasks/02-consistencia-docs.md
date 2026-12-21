# Task 02 — Consistência dos docs-mestre

**Plano:** `.agents/plans/fase-11-endurecimento-pos-consolidacao/plano.md`
**Status:** concluída
**Dependências:** —

## Objetivo

Alinhar a documentação-mestre com a realidade após as Fases 0–10: RPCs reais nas tabelas
de serviços, infra k8s (não compose) nos critérios, instruções de run no README, statuses
de discussões resolvidas na prática e árvore do `AGENTS.md` completa.

## Passos

1. `ARCHITECTURE.md` §3 (linhas 32–36): acrescentar os RPCs reais — auth `ListUsers`;
   catalog `DeleteProduct` + `ReleaseStock`; cart `ClearCart`; order `ListAllOrders` +
   `ConfirmOrder`; payment `ListPayments`. Linha do cart (34): trocar "Checkout (chama
   order via gRPC)" por "GetCart, AddItem, RemoveItem, ClearCart, Checkout (stub —
   orquestração no gateway, D-025)".
2. `ROADMAP.md` §3 (linhas 43, 49, 56, 63, 70): espelhar a mesma correção; §3.3 (cart)
   — descrever snapshot/orquestração no gateway em vez de "checkout desacoplado".
3. `visao-geral.md` (linhas 15, 49–53): infra = Docker Compose **infra-only** (RabbitMQ +
   Postgres por serviço + Redis); serviços/apps no Kubernetes (kind); critérios de sucesso
   por réplicas no k8s (não `docker compose up --scale`).
4. `README.md`: seção "Rodar a stack localmente" (cluster kind `estudo`,
   `kubectl apply -f k8s/`, `ci/pipeline.sh <servicio> [tag]`) + comandos do harness E2E
   (`e2e/harness/stack.sh up/down`) + modo dev da UI (Vite com proxy 8088).
5. `discussoes.md`: D-001 (linha 17) e D-007 (linha 89) → status **Resolvido** com
   evidência (monólito construído na Fase 1 e extraído nas Fases 2–3; `TokenService`
   instanciado no gateway/auth).
6. `AGENTS.md` §3: árvore completa — acrescentar `ci/`, `k8s/`, `.github/`, `.tools/`,
   `docker-compose.yml`, `pom.xml`, `grpc-lab/`, `jwt-lab/`, `rabbitmq-lab/`,
   `.agents/README.md`, `.agents/load-tests/` e a pasta `fase-11-endurecimento-pos-consolidacao/`.
7. `docker-compose.yml` cabeçalho (linhas 1–4): descrever o estado atual (infra-only,
   já expandido — não "será expandido").
8. `e2e/specs/smoke.spec.ts` (linhas 4–6): comentário desatualizado ("chegam nas tasks
   04–06") → refletir que as specs existem (fluxo-feliz, falha-saga, idempotencia-retry,
   auth-autorizacao + 3 ui).

## Critérios de aceitação

- [x] Nenhuma tabela de RPCs omite RPCs existentes nos protos (`grep "rpc "` nos protos).
- [x] Nenhum doc descreve compose como runtime dos serviços (realidade: k8s).
- [x] README tem instruções de run (kind + manifests + pipeline + harness).
- [x] D-001/D-007 com status Resolvido; árvore do AGENTS.md reflete o repo real.
- [x] Cabeçalho do compose e comentário do smoke.spec atualizados.

## Notas

**Evidências (validado):**
- RPCs reais conferidos com `grep "rpc " */src/main/proto/*.proto` (dono): auth += `ListUsers`;
  catalog += `DeleteProduct`+`ReleaseStock`; cart += `ClearCart` (Checkout = stub); order +=
  `ListAllOrders`+`ConfirmOrder`; payment += `ListPayments`. Tabelas de `ARCHITECTURE.md` §3
  (linhas 32-36) e `ROADMAP.md` §3 (linhas 43, 49, 55-56, 63, 70) atualizadas; cart agora
  descreve "Checkout (stub — orquestração no gateway, D-025)" (alinhado à nota §3 e D-025).
- Infra k8s: `visao-geral.md` linha 15 (infra-only + kind) e critérios de sucesso (linhas
  49-53) + tabela do roteiro (+Fase 11) atualizados; `ARCHITECTURE.md` §7 (linhas 78-82)
  alinhado ao ROADMAP §7 (compose = infra, apps no kind, escala por réplicas). `grep` de
  resíduo "sobe tudo / 6 serviços + RabbitMQ" → nenhum (exceto o já corrigido).
- `README.md`: nova seção "Rodar a stack localmente" (kind + `docker compose up -d` +
  `kubectl apply -f k8s/` + `ci/pipeline.sh catalog`) + comandos do harness no bloco de
  Testes E2E (`stack.sh up/down`, `npx playwright test`).
- `discussoes.md`: D-001 (linha 17) e D-007 (linha 89) → **Resolvido** com evidência das
  Fases 1-3 (monólito construído/extraído; TokenService instanciado `@Component` no gateway).
- `AGENTS.md` §3: árvore completa — raiz agora lista README.md, docker-compose.yml, pom.xml,
  .gitignore, .github/workflows/, .tools/, ci/, k8s/, serviços (auth..gateway), monolith/,
  labs (grpc/jwt/rabbitmq), e2e/, ui/; `.agents/` += README.md + load-tests/ (ScaleCheck.java,
  fase-5-load-catalog.js). Verificado com `ls .agents/` (README.md, docs, load-tests, plans).
- `docker-compose.yml` cabeçalho (linhas 1-4): descreve o estado atual (infra-only, já
  expandido — ADR-004; Postgres por serviço 5432 monolito + 5433-5438 serviços; apps no kind).
- `e2e/specs/smoke.spec.ts` (linhas 3-10): comentário desatualizado corrigido — as specs do
  plano já existem (4 api + 3 browser da Fase 9).

- A Fase 10 / Task 02 já atualizou parte dos docs (README/ROADMAP/ARCHITECTURE/visao-geral)
  — esta task corrigiu o que ficou de fora (RPCs admin, linha 15 + critérios do visao-geral,
  §7 do ARCHITECTURE, árvore do AGENTS, cabeçalho do compose, D-001/D-007, smoke.spec).
