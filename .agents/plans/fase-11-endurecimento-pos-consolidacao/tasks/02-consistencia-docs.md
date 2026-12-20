# Task 02 — Consistência dos docs-mestre

**Plano:** `.agents/plans/fase-11-endurecimento-pos-consolidacao/plano.md`
**Status:** pendente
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

- [ ] Nenhuma tabela de RPCs omite RPCs existentes nos protos (`grep "rpc "` nos protos).
- [ ] Nenhum doc descreve compose como runtime dos serviços (realidade: k8s).
- [ ] README tem instruções de run (kind + manifests + pipeline + harness).
- [ ] D-001/D-007 com status Resolvido; árvore do AGENTS.md reflete o repo real.
- [ ] Cabeçalho do compose e comentário do smoke.spec atualizados.

## Notas

- Verificação dos RPCs reais: `grep "rpc " */src/main/proto/*.proto` (auth, catalog,
  cart, order, payment, notification + cópias em monolith/gateway).
- A Fase 10 / Task 02 já atualizou parte dos docs (README/ROADMAP/ARCHITECTURE/
  visao-geral) — esta task corrige o que ficou de fora (RPCs, linha 15 do visao-geral,
  critérios obsoletos, árvore do AGENTS).
