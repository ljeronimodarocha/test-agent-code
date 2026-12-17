# Task 01 — Extensões do backend: rotas admin + /auth/refresh

**Plano:** `.agents/plans/fase-9-ui-front-end/plano.md`
**Status:** concluída
**Dependências:** —

## Objetivo

Expor no backend a superfície que a área admin e a renovação de sessão precisam: RPCs `ListUsers` (auth), `ListAllOrders` (order), `ListPayments` (payment) e rotas do gateway `POST /auth/refresh`, `GET /admin/users`, `GET /admin/orders`, `GET /admin/payments` (política ADMIN).

## Passos

1. `auth/src/main/proto/auth.proto`: adicionar `rpc ListUsers` + mensagens `ListUsersRequest`/`ListUsersResponse` (users com id, email, role). Implementar no auth-service (service + consulta no repositório).
2. `order/src/main/proto/order.proto`: adicionar `rpc ListAllOrders` + mensagens. Implementar no order-service (todos os pedidos, sem filtro por `userId`).
3. `payment/src/main/proto/payment.proto`: adicionar `rpc ListPayments` + mensagens. Implementar no payment-service.
4. Atualizar as cópias dos protos no gateway (`gateway/src/main/proto/`: `auth.proto`, `order.proto`) e **adicionar `payment.proto`** (hoje ausente — o gateway não fala com payment diretamente).
5. Gateway: novas rotas no `GatewayConfig` (`auth-refresh` POST `/auth/refresh`; `admin-users`/`admin-orders`/`admin-payments` GET) + handlers nos adapters (`AuthAdapter.refresh`; novo `AdminAdapter` ou extensão dos existentes) + entradas em `RoutePolicies` (refresh PUBLIC; admin ADMIN).
6. `mvn -q compile` (mono-repo inteiro).
7. Validação via port-forward (gateway 8088): refresh com refresh_token → novos tokens; rotas admin com token ADMIN → 200; token USER → 403; sem token → 401.
8. Re-executar a suíte E2E API-only existente (sem regressão).

## Critérios de aceitação

- [x] RPCs `ListUsers`/`ListAllOrders`/`ListPayments` existem no proto + implementação (compile OK).
- [x] Gateway expõe `/auth/refresh` + 3 rotas admin; políticas corretas (PUBLIC/ADMIN, fail-closed).
- [x] Validação manual: refresh devolve novos tokens; admin 200 (ADMIN), 403 (USER), 401 (sem token).
- [x] Suíte E2E existente continua passando (sem regressão).

## Notas

- O gateway hoje não tem `payment.proto` (não fala com payment diretamente) — adicionar é parte desta task.
- O RPC `Refresh` já existe no auth-service (`RefreshRequest.refresh_token` → `RefreshResponse` access+refresh); a rota do gateway é nova.
- `ListOrders` (por userId) permanece inalterado; `ListAllOrders` é novo.
- Erros na borda seguem o `GrpcBridge.statusOf` (401/403/400/404/409/503/500).

## Evidências (validação)

- `mvn -q compile` do mono-repo inteiro: OK. `mvn clean package` dos 4 módulos alterados: OK (jar limpo — o build incremental anterior tinha classes com erro de compilação embutido no order).
- Imagens reconstruídas e publicadas no registry local (`estudo-registry:5000/estudo/<svc>`), deploys isolados via `set image` (tag `r2` para forçar pull novo no node — a tag `:local` em cache não era re-busada); pods auth/order/payment/gateway 1/1 Running.
- `k8s/gateway.yaml`: adicionado `GRPC_SERVICE_PAYMENT_HOST=payment` (o gateway passa a falar com payment).
- Validação manual via port-forward (gateway):
  - `POST /auth/refresh` com refresh_token → novos tokens (accessToken/refreshToken) — 200.
  - `POST /auth/refresh` sem `refresh_token` → 400; com token inválido → 401 (UNAUTHENTICATED do auth-service mapeado pelo statusOf).
  - `GET /admin/users` com token ADMIN → 200 (lista: e2e-admin ADMIN + user registrado USER); com token USER → 403 ("role ADMIN necessario para esta rota"); sem token → 401.
  - `GET /admin/orders` ADMIN → 200; `GET /admin/payments` ADMIN → 200.
- Suíte E2E API-only existente: **5 passed (3.3m)** — sem regressão (smoke, auth/autorizacao, fluxo feliz, falha da saga, idempotência+retry).
- Observação de processo: `ci/pipeline.sh` roda `mvn test` (não `package`) — o Dockerfile pega `target/*.jar` que pode ser antigo; para images novas é preciso `mvn package` antes (ou `clean package`). Registrado para as próximas tasks.