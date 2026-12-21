# Decisões Técnicas (ADRs)

Decisões **fechadas** para o estudo. Fonte: `ROADMAP.md` §8 ("Decisões (fechadas)").

> Regra (ver `AGENTS.md` §4): não reabra sem novo ADR + discussão em `discussoes.md`.

Formato: **status → contexto → decisão → consequências**.

---

## ADR-001 — Stack: Java 21 + Spring Boot 3

- **Status:** Aceita
- **Contexto:** Precisar de uma stack moderna, produtive e com bom suporte a gRPC/mensageria.
- **Decisão:** Usar Java 21 + Spring Boot 3 como base de todos os serviços.
- **Consequências:** Ecossistema maduro (Spring Data, AMQP, Cloud Gateway). gRPC via `grpc-java` + `net.devh:grpc-server-spring-boot-starter`.

## ADR-002 — Comunicação síncrona: gRPC

- **Status:** Aceita
- **Contexto:** Chamadas entre serviços precisam de contrato forte, deadlines e baixo overhead.
- **Decisão:** gRPC para chamadas síncronas; contratos `.proto` por serviço; deadlines e retry policy obrigatórios.
- **Consequências:** Exige interceptors para metadata (JWT) e logging. REST só na borda (gateway).

## ADR-003 — Eventos assíncronos: RabbitMQ

- **Status:** Aceita
- **Contexto:** Efeitos colaterais (notificação, eventos de pedido) não devem bloquear o fluxo principal.
- **Decisão:** RabbitMQ via Spring AMQP; exchange por evento (topic); DLQ configurada; retry com backoff.
- **Consequências:** Infra adicional no compose; exige idempotência no consumidor.

## ADR-004 — Banco por serviço: Postgres + Flyway

- **Status:** Aceita
- **Contexto:** Evitar acoplamento de dados entre serviços.
- **Decisão:** 1 container Postgres por serviço; nenhum serviço lê o schema do vizinho; Spring Data JPA + Flyway por serviço.
- **Consequências:** Mais containers; migrações independentes; facilita extração gradual do monólito.

## ADR-005 — Autenticação: JWT no gateway + propagação em metadata

- **Status:** Aceita
- **Contexto:** Evitar que cada serviço reimplemente autenticação (SSO).
- **Decisão:** JWT (access/refresh) emitido pelo `auth-service`; validado no gateway; propagado nos metadados gRPC.
- **Consequências:** Interceptors de autenticação em cada serviço; cart/order exigem auth.

## ADR-006 — Saga pedido→pagamento: orquestrador no order-service

- **Status:** Aceita
- **Contexto:** Sem transação distribuída; falha de pagamento não deve corromper pedidos.
- **Decisão:** `order-service` orquestra a saga (ReserveStock → Charge → confirmar/cancelar) com compensação; sem two-phase commit.
- **Consequências:** Máquina de estados no order; eventos `order.created/confirmed/cancelled`.

## ADR-007 — Idempotência no payment

- **Status:** Aceita (estratégia confirmada — D-003 resolvido: opcao (a))
- **Contexto:** Retry de cobrança não deve duplicar charge.
- **Decisão:** `idempotency_key` no proto `Charge`; `payment-service` deduplica via unicidade no banco (`payments.idempotency_key` UNIQUE).
- **Consequências:** Tabela `payments` com `idempotency_key` UNIQUE. Corrida (duas chamadas concorrentes com a mesma key) tratada no `PaymentService`: cada tentativa em transacao propria (`TransactionTemplate`); ao estourar o UNIQUE, re-le em nova transacao e devolve a cobranca existente (detalhe: apos o estouro o PostgreSQL aborta a transacao — "current transaction is aborted" — logo a re-leitura exige nova transacao). Validado na Fase 5 / Task 03.

## ADR-008 — Mono-repo inicial (módulos por serviço)

- **Status:** Aceita
- **Contexto:** Estudar build por serviço sem a complexidade de multi-repo.
- **Decisão:** Começar mono-repo com um módulo Maven/Gradle por serviço.
- **Consequências:** Build unificado no início; possível migração para multi-repo na Fase 6.

## ADR-009 — Notificações simuladas

- **Status:** Aceita (persistência: D-005 resolvido — opção (b))
- **Contexto:** Foco no padrão de eventos, não em provider de e-mail real.
- **Decisão:** Notificações simuladas (log/console), com DLQ e retry/backoff.
- **Consequências:** `notification-service` consome eventos e persiste em `notifications` (D-005 opcao (b)).

## ADR-010 — Pastas de apoio à IA agrupadas em `.agents/`

- **Status:** Aceita (ver D-009)
- **Contexto:** Organizar as pastas que auxiliam o desenvolvimento guiado por IA sem misturar "config de ferramenta" (convencional com prefixo `.`) com "conteúdo", mantendo a raiz limpa.
- **Decisão:** Agrupar `docs/` e `plans/` sob `.agents/` (`.agents/docs/`, `.agents/plans/`). `.agents/` passa a ser a **pasta padrão** de arquivos que um agente cria para auxiliar o desenvolvimento guiado por IA (regra 8 do `AGENTS.md`); a raiz fica reservada só aos documentos-mestre (`AGENTS.md`, `ROADMAP.md`, `ARCHITECTURE.md`, `README.md`).
- **Consequências:** Referências atualizadas em todos os `.md`; histórico preservado via `git mv`; discoverability mantida pelo mapa do `AGENTS.md`. Evita o prefixo `.` por pasta, que feria a semântica de "config de ferramenta" e é omitido por default em várias ferramentas/agents.

## ADR-011 — Fluxo de trabalho: branch por fase + MR

- **Status:** Aceita (ver D-017)
- **Contexto:** O repo foi publicado no GitHub. As implementações das fases (features emergentes dos planos) precisam de um fluxo de versionamento com isolamento, revisão e integração controlada.
- **Decisão:** Ao iniciar a implementação de uma fase (plano pronto), criar a branch `feature/<fase>-<slug>` (kebab-case, minúsculas, sem acentos) declarada no plano da fase; todas as alterações da fase acontecem nessa branch; ao final, commit + push + MR para `master`.
- **Consequências:** `master` permanece estável durante a implementação; o MR revisa a fase completa. Codificado na regra 9 do `AGENTS.md`.

## ADR-012 — Stack da UI: React + Vite + TypeScript

- **Status:** Aceita (ver D-018)
- **Contexto:** Fase 9 cria a front-end do e-commerce; a stack precisava ser decidida.
- **Decisão:** SPA em **React + Vite + TypeScript** na pasta `ui/`, consumindo o gateway via base relativa `/api`.
- **Consequências:** Build com Vite; dev server com proxy (ferramenta de desenvolvimento); produção servida por nginx (ADR-014). Não usar SSR (Next.js) nem JS puro sem build.

## ADR-013 — Extensões do gateway: rotas admin + /auth/refresh

- **Status:** Aceita (ver D-019 e D-020)
- **Contexto:** A área admin precisa de usuários/todos os pedidos/pagamentos; a sessão precisa renovar o access token.
- **Decisão:** RPCs novos `ListUsers` (auth), `ListAllOrders` (order), `ListPayments` (payment) + rotas gateway `POST /auth/refresh` (PUBLIC, chama o RPC `Refresh` existente) e `GET /admin/users`, `GET /admin/orders`, `GET /admin/payments` (política ADMIN, fail-closed). O gateway passa a ter cópia de `payment.proto` (ausente hoje).
- **Consequências:** `ListOrders` (por userId) permanece; `ListAllOrders` é novo. Adapters seguem o padrão `AbstractRestAdapter`/`RoutePolicies`/`GrpcBridge`.

## ADR-014 — Runtime da UI: container nginx + manifest k8s

- **Status:** Aceita (ver D-021)
- **Contexto:** Como implantar a UI no estudo.
- **Decisão:** `ui/Dockerfile` multi-stage (build node → nginx:alpine servindo `dist/` + proxy `/api/*` → `gateway:8088` intra-cluster) + `k8s/ui.yaml` (Deployment + Service ClusterIP) no cluster kind `estudo`.
- **Consequências:** Mesmo padrão das Fases 2–6 (deployável por serviço); resources leves (nginx ~128Mi — D-016 aplica-se aos apps Java). Dev continua via proxy do Vite.

## ADR-015 — Browser E2E com Playwright (reabre D-011)

- **Status:** Aceita (ver D-022)
- **Contexto:** D-011 escolheu API-only porque não havia UI; a Fase 9 cria a UI.
- **Decisão:** Projeto browser (Playwright chromium) na suíte `e2e/` cobrindo login (USER/ADMIN), fluxo feliz do cliente (catálogo → carrinho → checkout → pedidos → notificação) e gestão do admin (CRUD produto + listagens). Reusa harness (`stack.sh`, `cleanup.sh`, `failure-mode.sh`) + seed.
- **Consequências:** `npx playwright install chromium`; specs browser alvo da UI implantada (port-forward), não o gateway direto.

## ADR-016 — Publicação pós-commit da saga (fecha D-027)

- **Status:** Aceita (ver D-027 — Resolvido)
- **Contexto:** `OrderService.create` publicava `order.created` **dentro** da transação
  DB (risco de evento fantasma/perdido em rollback) e a saga (ReserveStock + Charge,
  2–3s com retries) rodava dentro da mesma transação aberta, segurando a conexão.
- **Decisão:** opção (b) de D-027 — publicação **pós-commit** via `TransactionTemplate`
  (transação curta por estado: persistência do PENDING e de cada transição) + publicação
  síncrona dos eventos (`order.created/confirmed/cancelled`) **após o commit**. A saga
  (`runSaga`) roda fora da transação DB; o contrato da API permanece (o gateway espera o
  status final da saga na resposta do `CreateOrder`). Equivalente semântico a
  `@TransactionalEventListener(AFTER_COMMIT)`, mas síncrono e sem broker de eventos
  internos — mantém o estudo simples e testável.
- **Consequências:** rollback não publica fantasma (teste `OrderServicePostCommitTest`
  verifica ordenação commit→publish e rollback sem publicação). Sem garantia de entrega
  se o processo morrer entre commit e publish — lacuna aceita para o estudo; a opção (a)
  outbox (tabela `order_events` já existe, relay publica após commit) fica para uma fase
  futura de produção. `publisher-confirm`/`publisher-returns` do RabbitTemplate
  avaliados e mantidos desligados (fire-and-forget) — consistente com a opção (c) de
  entrega; o outbox futuro cobriria isso.

## ADR-017 — Retry em DEADLINE_EXCEEDED para Charge idempotente (fecha D-028)

- **Status:** Aceita (ver D-028 — Resolvido)
- **Contexto:** a flakiness do E2E tem raiz nos restarts do payment: o canal gRPC
  order→payment fica instável → `DEADLINE_EXCEEDED waiting_for_connection` → o
  `GrpcRetry` retenta **só UNAVAILABLE** (decisão intencional da Fase 5) → a saga
  cancela → 500. Os sleeps fixos no E2E (3s×8/12) mascaravam, não corrigiam.
- **Decisão:** opção (c) de D-028 — híbrido. `GrpcRetry` ganha dois modos:
  `call` (operacoes NÃO idempotentes — ReserveStock/ReleaseStock/Refund — retenta só
  em UNAVAILABLE, como antes) e `callIdempotent` (operações idempotentes — **Charge** —
  retenta também em DEADLINE_EXCEEDED). Charge é doubly-safe pela idempotency key
  `order-<id>` (ADR-007/D-003): mesmo que o servidor já ter processado a cobrança, o
  retry devolve o MESMO pagamento (dedup no banco), logo retentar não duplica. O
  `OrderService.runSaga` usa `callIdempotent` apenas no Charge. No E2E, os sleeps
  fixos viram `expect.poll` e o Playwright passa a `retries: 1` (rede de segurança).
- **Consequências:** a raiz da flakiness é endereçada no backend (retry em DEADLINE dá
  tempo ao canal reconectar após restart do payment) + defesa em profundidade no E2E
  (poll + retry). Operações não idempotentes mantêm a semântica anterior (sem retry em
  DEADLINE — um retry poderia dobrar reserva/estorno). Backoff continua 200→400ms,
  3 tentativas. Sem mudança de contrato (o gateway ainda espera o status final da saga).

---

## ADR-018 — Convenção de registry: manter os três papéis (fecha D-026)

**Contexto:** Coexistem três convenções de imagem (D-026): (1) os manifests k8s pinam
`estudo-registry:5000/estudo/<svc>:local` (baseline local); (2) o pipeline local
`ci/pipeline.sh` builda e publica em `estudo-registry:5000/estudo/<svc>:<tag>` +
`kubectl set image` (loop de dev); (3) o CI publica em `ghcr.io/<owner>/<repo>/<svc>:<sha>`
(artefato; deploy gated no secret KUBECONFIG — pulado local). A tag `:local` fica em cache
no node do kind (imagePullPolicy — task 09) e não é re-puxada; `kubectl apply -f
k8s/<svc>.yaml` reverte o deploy para o baseline `:local`. Risco: a imagem que o CI
testa/builda (GHCR) não é a que roda no kind local.

- **Decisão:** opção (c) de D-026 — **manter os três com papéis claros** e documentar a
  armadilha do `:local`. Não unificar nesta fase (unificar exige decisão de infra do kind).
  - Manifests (`kubectl apply -f k8s/`) = **baseline local** (estado conhecido bom).
  - `ci/pipeline.sh` = **loop de dev** (build/test/imagem → push `estudo-registry:5000` →
    `kubectl set image`).
  - CI = **artefato** (build/test/imagem → push GHCR) + deploy documentado (gated no
    KUBECONFIG, pulado local).
  Papéis + armadilha documentados em `README.md` (seção "Convenção de registry e imagens")
  e neste ADR.
- **Consequências:** sem mudança de código — só documentação. O drift CI↔cluster é
  registrado como **conscious gap**: o CI produz/testa o artefato GHCR, mas o kind local
  roda a imagem do registry local (baseline `:local` ou tag do pipeline); o runner não
  alcança o kind local (sem KUBECONFIG). Unificar (opções (a) GHCR único / (b) registry
  local único) exige decisão de infra do kind (auth/egress — pacotes GHCR default privados)
  e merece plano próprio — reabre só com novo ADR. A armadilha do `:local` fica explícita:
  após `pipeline.sh` (set image de um tag específico), re-aplicar o manifesto reverte o
  deploy para `:local` (cache no node, sem re-pull).
