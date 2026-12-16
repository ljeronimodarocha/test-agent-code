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