# Arquitetura do Projeto — E-commerce em Microsserviços

> Documento de referência da **arquitetura-alvo** do estudo. Fonte: `ROADMAP.md` (seções 2 e 4). Qualquer mudança aqui deve estar consistente com o plano mestre e com os ADRs em `.agents/docs/decisoes-tecnicas.md`.

## 1. Visão geral

Domínio: loja (e-commerce) simplificada. Monólito de referência (Fase 1) é extraído gradualmente para os serviços abaixo.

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

## 2. Regras de ouro

1. **Banco por serviço** — nenhum serviço lê o schema do vizinho (verificável no docker compose).
2. **gRPC para chamadas síncronas** entre serviços (contrato via `.proto`, deadlines e retries); **RabbitMQ para efeitos assíncronos**.
3. **Saga para pedido→pagamento** — sem transação distribuída; compensação em cancelamento.
4. **JWT validado no gateway** e propagado nos metadados gRPC.

## 3. Os 6 microsserviços

| Serviço | Responsabilidade | API gRPC | Dados (Postgres próprio) | Eventos |
|---|---|---|---|---|
| **auth-service** | Registro, login, JWT (access/refresh), bcrypt, roles | Register, Login, Refresh, GetMe, ListUsers | `users` (id, email, password_hash, role) | — |
| **catalog-service** | CRUD de produtos/categorias, busca, reserva de estoque | ListProducts, GetProduct, CreateProduct, UpdateProduct, DeleteProduct, ReserveStock, ReleaseStock | `products`, `categories`, `stock` | — |
| **cart-service** | Carrinho por `user_id`: adicionar/remover itens, totalizar | GetCart, AddItem, RemoveItem, ClearCart, Checkout (stub — orquestração no gateway, D-025) | `carts`, `cart_items` | — |
| **order-service** (orquestrador da saga) | Criar pedido (pending); orquestrar saga: ReserveStock → Charge → confirmar/cancelar | CreateOrder, GetOrder, ListOrders, ListAllOrders, ConfirmOrder, CancelOrder | `orders`, `order_items`, `order_events` | Publica `order.created`, `order.confirmed`, `order.cancelled`; chama o payment via **Charge síncrono gRPC** (idempotente), não consome evento do payment |
| **payment-service** | Cobrança simulada com idempotency key; estorno em cancelamento | Charge, GetPayment, Refund, ListPayments | `payments` (id, order_id, amount, status, idempotency_key) | — |
| **notification-service** | Consumir eventos e "enviar" notificação simulada (log/console) | ListNotifications (histórico) | `notifications` (id, event_type, payload, status) | Consome `order.confirmed`, `order.cancelled`... |

> Nota (Fase 10 / D-025): o RPC `GetMe` existe no contrato do auth-service, mas o gateway
> **não** expõe uma rota `/me` — superfície interna sem uso na borda/UI. O checkout é
> orquestrado pelo **gateway** (ver §5); o RPC `Checkout` do cart é um stub.

Extras didáticos por serviço:
- **catalog**: cache Redis + paginação.
- **cart**: cleanup de carrinhos abandonados (jobs/TTL).
- **payment**: gateway externo com atraso/falha aleatórios → ensina deadline/retry/timeout do gRPC.
- **notification**: dead-letter queue + backoff.

## 4. Infra transversal

- **API Gateway:** Spring Cloud Gateway (REST externo → gRPC interno) + validação de JWT.
- **Mensageria:** Spring AMQP (RabbitMQ) — exchange por evento (topic), DLQ configurada.
- **Banco por serviço:** Postgres (1 container por serviço) + Spring Data JPA/Flyway por serviço.
- **Docker Compose (base da Fase 0):** infra — RabbitMQ + Postgres por serviço + Redis; os serviços/apps rodam no Kubernetes (kind, a partir da Fase 6).
- **Observabilidade mínima:** logs estruturados (JSON via logback + logstash-logback-encoder, campo `service` + `requestId` no MDC) + health endpoint (actuator) em cada serviço — HTTP de observacao: auth 8090, catalog 8091, cart 8092, order 8093, payment 8094, notification 8095, gateway 8088.
- **Deadlines + retries (ADR-002):** deadline por chamada em todas as chamadas gRPC (2s padrão; 4s no CreateOrder do gateway); retry com backoff exponencial (200ms→400ms, jitter, 3 tentativas) SOMENTE em `UNAVAILABLE` — `GrpcRetry` nos serviços (order/cart) e `grpcCall` (reactor `Retry.backoff`) no gateway; `DEADLINE_EXCEEDED` não é retentado e mapeia para 503 na borda.

## 5. Fluxo principal (checkout)

1. Cliente autentica via gateway → `auth-service` (Login) emite JWT.
2. Cliente monta carrinho no `cart-service` (AddItem/RemoveItem).
3. Cliente faz checkout: o **gateway** orquestra (GetCart → CreateOrder com snapshot do carrinho → ClearCart só se CONFIRMED) → pedido `pending`, evento `order.created`. O RPC `Checkout` do cart é um stub; a orquestração vive no gateway (D-025). A saga pedido→pagamento continua no order-service (passo 4).
4. `order-service` orquestra a saga:
   - `ReserveStock` no `catalog-service`;
   - `Charge` no `payment-service` (com idempotency key).
5. Sucesso → pedido `confirmed`, evento `order.confirmed` → `notification-service` consome e simula envio.
6. Falha (ex.: pagamento) → compensação: libera estoque, `Refund` se necessário, pedido `cancelled`, evento `order.cancelled` → notificação.

## 6. Pontos específicos de Java/gRPC

- Contratos `.proto` **por serviço** (ex.: `auth.proto`, `catalog.proto`, `order.proto`...).
- `grpc-java` + `net.devh:grpc-server-spring-boot-starter` para expor gRPC no Spring Boot.
- Aprender na prática: **deadlines, retry policy, propagação de metadata (JWT), interceptors de logging/autenticação**.
- **Mono-repo vs multi-repo:** começar mono-repo com um módulo Maven/Gradle por serviço (estudo de build por serviço). Ver `.agents/docs/decisoes-tecnicas.md` (ADR-008).

## 7. Critérios de sucesso da arquitetura

- `docker compose up` sobe a **infra** (RabbitMQ + Postgres por serviço + Redis); os serviços/apps rodam no Kubernetes (kind) e cada um responde sozinho.
- Fluxo completo: registrar → carrinho → checkout → pagamento → notificação.
- Falha proposital no payment → order volta a pending/cancelled (saga compensa).
- Nenhum serviço acessa banco do vizinho (verificável no compose/k8s: 1 banco por serviço).
- Escalar só o catalog (réplicas no k8s) sem mexer nos outros.
- gRPC com deadline configurado em todas as chamadas entre serviços.