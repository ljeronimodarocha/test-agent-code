# Roadmap: Microsserviços — E-commerce em Java/Spring + gRPC

Stack decidida: Java 21 + Spring Boot 3, comunicação síncrona via gRPC, eventos via RabbitMQ, Postgres por serviço, notificações simuladas (log/console).

## 1. O problema que os microsserviços resolvem

Monólito (ponto de partida do estudo):
- Deploy único: pequena mudança exige redesployar tudo.
- Schema gigante compartilhado: acoplamento de dados.
- Escala acoplada: picos de catálogo exigem escalar o app inteiro.
- Falta de isolamento de falhas: um bug derruba o fluxo inteiro.
- Times bloqueados: um repo/schema = conflitos e fila de merge.

Microsserviços atacam exatamente esses pontos: serviço pequeno, dono do próprio banco, deployável sozinho, comunicação via rede/eventos.

## 2. Arquitetura

Domínio: loja (e-commerce) simplificada.

```
                     ┌──────────────┐
                     │ API Gateway  │  (REST externo -> gRPC interno)
                     └──────┬───────┘
         ┌──────────┬───────┼───────┬──────────┐
    auth-service  catalog  cart    order     payment    notification
         │         │       │       │         │           ▲
         └─────────┴───────┴───────┴─────────┘           │
          (cada um com seu PRÓPRIO Postgres)             │
                 RabbitMQ (eventos assíncronos) ─────────┘
```

Regras de ouro do estudo:
1. Banco por serviço — nenhum serviço lê o schema do vizinho.
2. gRPC para chamadas síncrona entre serviços (contrato via .proto, deadlines e retries); RabbitMQ para efeitos assíncronos.
3. Saga para pedido→pagamento (sem transação distribuída).
4. JWT validado no gateway e propagado nos metadados gRPC.

## 3. Os 6 microsserviços (problema → solução)

### 3.1 auth-service
- Problema que resolve: login/cadastro centralizados (SSO), sem cada serviço reimplementar autenticação; escala de autenticação isolada.
- Responsabilidade: registro, login, JWT (access/refresh), bcrypt, roles.
- API (gRPC): Register, Login, Refresh, GetMe, ListUsers.
- Dados: users (id, email, password_hash, role).

### 3.2 catalog-service
- Problema que resolve: leitura pesada (produtos/busca) escala e cacheia sozinha; time de produto evolui sem tocar checkout.
- Responsabilidade: CRUD de produtos/categorias, busca, estoque (reserva via gRPC do order).
- API (gRPC): ListProducts, GetProduct, CreateProduct, UpdateProduct, DeleteProduct, ReserveStock, ReleaseStock.
- Dados: products, categories, stock.
- Extra didático: cache Redis + paginação.

### 3.3 cart-service
- Problema que resolve: carga de escrita volátil (adicionar/remover itens) isolada; carrinho persistente por usuário; checkout desacoplado.
- Responsabilidade: carrinho por user_id, adicionar/remover item, totalizar (snapshot/checkout orquestrado no gateway — D-025).
- API (gRPC): GetCart, AddItem, RemoveItem, ClearCart, Checkout (stub — orquestração no gateway, D-025).
- Dados: carts, cart_items.
- Extra didático: cleanup de carrinhos abandonados (jobs/TTL).

### 3.4 order-service (orquestrador da saga)
- Problema que resolve: máquina de estados do pedido isolada; falha de pagamento não corrompe pedidos; auditoria/histórico.
- Responsabilidade: criar pedido (pending), orquestrar saga: ReserveStock (catalog) → Charge (payment) → confirmar/cancelar.
- API (gRPC): CreateOrder, GetOrder, ListOrders, ListAllOrders, ConfirmOrder, CancelOrder.
- Dados: orders, order_items, order_events.
- Eventos: publica order.created/confirmed/cancelled; consome resultado do payment.

### 3.5 payment-service
- Problema que resolve: cobrança isolada (idempotência, retries, estorno); só ele conhece o gateway de pagamento; retry não duplica cobrança.
- Responsabilidade: cobrar (simulado), idempotency key no proto, estorno em cancelamento.
- API (gRPC): Charge, GetPayment, Refund, ListPayments.
- Dados: payments (id, order_id, amount, status, idempotency_key).
- Extra didático: gateway externo com atraso/falha aleatórios → ensina deadline/retry/timeout do gRPC.

### 3.6 notification-service
- Problema que resolve: efeitos colaterais (e-mail/SMS) desacoplados do fluxo principal; checkout não espera e-mail; retries automáticos.
- Responsabilidade: consumir eventos (order.confirmed, order.cancelled...) e "enviar" notificação simulada (log/console).
- API (gRPC): ListNotifications (histórico).
- Dados: notifications (id, event_type, payload, status).
- Extra didático: dead-letter queue + backoff.

## 4. Infra transversal (parte do plano)
- API Gateway: Spring Cloud Gateway (REST externo → gRPC interno) + validação de JWT.
- Mensageria: Spring AMQP (RabbitMQ) — exchange por evento (topic), DLQ configurada.
- Banco por serviço: Postgres (1 container por serviço) + Spring Data JPA/Flyway por serviço.
- Docker Compose (base da Fase 0): **infra** — RabbitMQ + Postgres por serviço + Redis. Os serviços/apps em si rodam no Kubernetes (kind, a partir da Fase 6); a stack de observabilidade (Prometheus/Grafana/Jaeger) também vive no cluster.
- Observabilidade mínima: logs estruturados + health endpoint (actuator) em cada serviço.

### Pontos específicos de Java/gRPC no estudo
- Contratos .proto por serviço (ex.: auth.proto, catalog.proto, order.proto...).
- grpc-java / net.devh:grpc-server-spring-boot-starter para expor gRPC no Spring Boot.
- Aprender na prática: deadlines, retry policy, propagação de metadata (JWT), interceptors de logging/autenticação.
- Mono-repo vs multi-repo: começar mono-repo com um módulo Maven/Gradle por serviço (estudo de build por serviço).

## 5. Roteiro de estudo (fases)

- Fase 0 — Fundações (3–4 dias): Docker/Compose, gRPC/proto, Postgres, JWT, RabbitMQ básico.
- Fase 1 — Monólito de referência (2 dias): um app Spring Boot com tudo + um banco; sentir a dor (deploy, schema, escala).
- Fase 2 — Extração gradual (1 semana): extrair auth-service, depois catalog-service; cada extração remove tabelas do monólito e expõe gRPC.
- Fase 3 — Assíncrono + saga (1 semana): RabbitMQ; order publica eventos; notification consome; saga pedido→pagamento com compensação.
- Fase 4 — Gateway + segurança (3 dias): Spring Cloud Gateway valida JWT e roteia; metadata gRPC com token; cart/order exigem auth.
- Fase 5 — Endurecimento (1 semana): health checks, retries com backoff, idempotência no payment, testes de contrato, load test no catalog (k6/ghz).
- Fase 6 — Produção-like (opcional, 1–2 semanas): Kubernetes, CI/CD por serviço, Prometheus/Grafana + tracing (OpenTelemetry).
- Fase 7 — Refatoramento do jwt-lab (1 dia): reorganizar o módulo da Fase 0 priorizando organização, legibilidade e performance (ver `.agents/plans/fase-7-refatoramento-jwt-lab/`).
- Fase 8 — Testes E2E com Playwright (concluída): suíte API-only contra o gateway (ver `.agents/plans/fase-8-e2e-playwright/`).
- Fase 9 — UI Front-end (concluída, 4–5 dias): SPA React+Vite+TS em `ui/` com área de cliente (catálogo, carrinho, checkout, pedidos, notificações) e área admin (produtos, usuários, pedidos, pagamentos); extensões no gateway (rotas admin + `/auth/refresh`); container nginx + k8s; browser E2E com Playwright (ver `.agents/plans/fase-9-ui-front-end/`).
- Fase 10 — Consolidação (concluída, 2–3 dias): correções pós-Fase 9 — CI (branch `master` + serviço `ui`), consistência dos docs-mestre com a arquitetura real, anti-drift de protos, logging estruturado + mapeamento de erro do bridge, ajustes rápidos da UI e teardown do harness E2E (ver `.agents/plans/fase-10-consolidacao/`).
- Fase 11 — Endurecimento pós-consolidação (em planejamento, 1–2 semanas): corretividade (saga publica eventos pós-commit — fecha D-027; estoque atômico no catalog sem oversell; checkout do gateway best-effort no clearCart; monólito preserva código de erro gRPC; sleep do payment fora da transação), segredos via env (`${JWT_SECRET:...}`), probes/CPU/securityContext no k8s, testes unitários dos 5 serviços críticos + contratos estendidos (cart→catalog, gateway→6 serviços), flakiness do E2E (D-028), higiene de CI (lint/secret scan/timeouts/concurrency), registry canônico (fecha D-026) (ver `.agents/plans/fase-11-endurecimento-pos-consolidacao/`).

## 6. Ordem de implementação
1. auth-service (base do JWT)
2. catalog-service (CRUD + cache)
3. cart-service (depende de auth)
4. order-service (início da saga)
5. payment-service (fecha a saga)
6. notification-service (fecha o loop de eventos)

## 7. Critérios de sucesso
- docker compose up sobe a **infra** (RabbitMQ + bancos por serviço + Redis); os serviços/apps rodam no Kubernetes (kind) e cada um responde sozinho.
- Fluxo completo: registrar → carrinho → checkout → pagamento → notificação.
- Falha proposital no payment → order volta a pending/cancelled (saga compensa).
- Nenhum serviço acessa banco do vizinho (verificável no compose/k8s: 1 banco por serviço).
- Escalar só o catalog (réplicas no k8s) sem mexer nos outros.
- gRPC com deadline configurado em todas as chamadas entre serviços.

## 8. Decisões (fechadas)
- Stack: Java 21 + Spring Boot 3, gRPC entre serviços (spring-grpc / grpc-java).
- Banco: Postgres por serviço (1 container cada) + Flyway.
- Broker: RabbitMQ (Spring AMQP).
- Notificações: simuladas (log/console), com DLQ e retry/backoff.
- Fluxo de trabalho: branch `feature/<fase>-<slug>` por fase + MR para `master` (ver ADR-011 / D-017).
