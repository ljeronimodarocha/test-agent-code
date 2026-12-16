# Task 01 — Gateway REST→gRPC

**Plano:** `.agents/plans/fase-4-gateway-seguranca/plano.md`
**Status:** concluída
**Dependências:** Fase 3 (serviços com gRPC)

## Objetivo

Criar o API Gateway (Spring Cloud Gateway) que traduz REST externo em chamadas gRPC internas.

## Passos

1. Criar o módulo/serviço `gateway` (Spring Cloud Gateway).
2. Definir rotas REST → serviços (ex.: `/auth/*`, `/catalog/*`, `/cart/*`, `/order/*`).
3. Implementar a tradução REST→gRPC (adapter que converte request REST em chamada gRPC ao serviço correspondente).
4. Subir o gateway e validar que uma chamada REST chega ao serviço via gRPC.

## Critérios de aceitação

- [x] Gateway sobe e roteia as rotas definidas.
- [x] Uma chamada REST externa é atendida via gRPC interno.
- [x] Resposta gRPC é convertida de volta para REST.

## Notas

ADR-002. O gateway é a única borda REST; interno é todo gRPC. A tradução é o ponto chave desta task.

**Evidências (2026-12-16):**

- Porta do gateway: **8088** (8080 ocupada no host pelo servidor de inferência do harness — mesma situação já registrada na Fase 1/Task 01 para o monólito em 8085).
- `mvn -pl gateway compile` ok; gateway sobe em ~2s (`Started GatewayApplication`).
- Arquitetura: `GrpcBridge` (filter central com mapeamento de erros 401/400/404/409/503/500 espelhando o `ApiExceptionHandler` do monólito) + adapters por serviço (`AuthAdapter`, `CatalogAdapter`, `CartAdapter`, `OrderAdapter`, `NotificationAdapter`) registrados em `GatewayConfig` por routeName. Stubs blocking gRPC encapsulados em `Mono.fromCallable().subscribeOn(Schedulers.boundedElastic())` com `withDeadlineAfter` por chamada (2s; checkout +2s extras por causa da saga).
- **Validação REST→gRPC→REST:**
  - `POST /auth/login` (bruno@ex.com) → 200 com accessToken/refreshToken (gRPC Login no auth-service 9090).
  - `POST /auth/register` (teste-gw@ex.com) → 200, userId 4 (gRPC Register).
  - `GET /products` → 200 com produto id 3 (gRPC ListProducts no catalog 9091); `GET /products/3` → 200.
  - `GET /cart` sem token → **401** `{"error":"Authorization Bearer obrigatorio"}`; com token → 200 (gRPC GetCart no cart 9092).
  - `POST /cart/items` {productId:3, quantity:2} → 200, total 159.8 (gRPC AddItem).
  - `GET /products/9999` → **404** (gRPC NOT_FOUND convertido).
  - `POST /orders/checkout` → 200 pedido **id 31 CONFIRMED** total 159.8 (saga rodou no order-service 9093: ReserveStock + Charge); carrinho limpo pós-checkout (gRPC ClearCart).
  - `GET /notifications?limit=2` → 200 com ids 20/21 (order.created + order.confirmed do pedido 31, gRPC ListNotifications no notification 9095).
  - `GET /orders` → 200 com histórico (gRPC ListOrders no order 9093).
- Correções durante a implementação: `map`→`flatMap` (writeJson retorna `Mono<Void>`); dependência `grpc-netty` (não-shaded) exigida pelo `GrpcSslConfigurer` do Spring Cloud Gateway; exceção síncrona do handler capturada via `Mono.fromCallable` + `flatMap` no bridge (401 sem token passou a sair certo).