# Task 01 — Extensões do backend: rotas admin + /auth/refresh

**Plano:** `.agents/plans/fase-9-ui-front-end/plano.md`
**Status:** pendente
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

- [ ] RPCs `ListUsers`/`ListAllOrders`/`ListPayments` existem no proto + implementação (compile OK).
- [ ] Gateway expõe `/auth/refresh` + 3 rotas admin; políticas corretas (PUBLIC/ADMIN, fail-closed).
- [ ] Validação manual: refresh devolve novos tokens; admin 200 (ADMIN), 403 (USER), 401 (sem token).
- [ ] Suíte E2E existente continua passando (sem regressão).

## Notas

- O gateway hoje não tem `payment.proto` (não fala com payment diretamente) — adicionar é parte desta task.
- O RPC `Refresh` já existe no auth-service (`RefreshRequest.refresh_token` → `RefreshResponse` access+refresh); a rota do gateway é nova.
- `ListOrders` (por userId) permanece inalterado; `ListAllOrders` é novo.
- Erros na borda seguem o `GrpcBridge.statusOf` (401/403/400/404/409/503/500).