# Task 02 — Propagação de JWT

**Plano:** `.agents/plans/fase-4-gateway-seguranca/plano.md`
**Status:** concluída
**Dependências:** 01

## Objetivo

Validar JWT no gateway e propagar o token nos metadados gRPC para os serviços.

## Passos

1. No gateway, validar o JWT recebido (assinatura + expiração) antes de rotear.
2. Rejeitar requisições com token ausente/inválido (401).
3. Propagar o token nos **metadados gRPC** da chamada interna (header/metadata `authorization`).
4. Nos serviços, adicionar um interceptor que lê o metadata e valida o token.
5. Testar: chamadas autenticadas passam o token; sem token o gateway bloqueia.

## Critérios de aceitação

- [x] Gateway valida JWT e devolve 401 sem token válido.
- [x] Token propagado nos metadados gRPC.
- [x] Interceptor de auth lê e valida o token no serviço.

## Notas

ADR-005. Reusa o lab JWT da Fase 0 (task 04). A validação final ocorre nos serviços via interceptor.

**Evidências (2026-12-16):**

- **Gateway valida antes de rotear:** `GrpcBridge.validateBearer` verifica assinatura + expiração do header recebido antes de acionar o handler; token inválido → 401 `{"error":"token invalido ou expirado"}`; header sem prefixo Bearer → 401. `AbstractRestAdapter.userId` também passou a mapear `JwtException` → 401 (antes caía em 500).
- **Propagação nos metadados:** novo `gateway/security/BearerCredentials` (CallCredentials) anexa o metadata `authorization` (valor cru `Bearer ...`) a cada chamada; helper `propagate(...)` aplicado nos 5 adapters (auth, catalog, cart, order, notification). Logs dos serviços confirmam: `[grpc-auth] metadata 'authorization' validada: cart.CartService/GetCart`, `order.OrderService/CreateOrder`, `payment.PaymentService/Charge`, `notification.NotificationService/ListNotifications`.
- **Interceptors nos serviços:** `JwtAuthInterceptor` (lê metadata, valida assinatura+expiração, fecha com UNAUTHENTICATED se inválido; anonimo segue) + `GrpcSecurityConfig` (bean `GrpcServerConfigurer` → `builder.intercept`) nos 6 serviços. jjwt 0.12.6 adicionado aos POMs de catalog/cart/order/payment/notification; `jwt.secret` nos application.properties (auth reusa `auth.jwt.secret`).
- **Prova de rejeição no serviço (chamada direta, sem gateway):** token válido → OK; payload adulterado → `UNAUTHENTICATED token invalido ou expirado`; sem metadata → anonimo passa (a exigência por rota é na borda — task 03).
- **Propagação service-to-service:** order-service lê o token do Context (posto pelo interceptor) e o propaga nas chamadas da saga (ReserveStock/Charge/ReleaseStock/Refund) via CallCredentials — checkout do pedido 32 CONFIRMED com validação nos logs de order e payment.
- **Validações via gateway (8088):** login bruno@ex.com → token; GET /cart com token → 200; sem token → 401 `Authorization Bearer obrigatorio`; GET /products (pública) → 200; checkout → pedido 32 CONFIRMED + carrinho limpo; GET /notifications → 200.
- **Nota didática:** appending de caractere ao FIM da assinatura ("+x") é no-op para o jjwt (base64url tolerante: 65 chars decodificam para os mesmos 48 bytes) — os testes de adulteração usaram payload/assinatura trocados, que são rejeitados corretamente.