# Task 08 — Secrets e configuração

**Plano:** `.agents/plans/fase-11-endurecimento-pos-consolidacao/plano.md`
**Status:** pendente
**Dependências:** —

## Objetivo

Tirar o segredo JWT hardcoded (valor idêntico em 7 files de config + monolito no código)
e dar override por ambiente; registrar os secrets plaintext do repo (escolha didática);
restringir o `role` do register.

## Passos

1. JWT secret com override por env (precedente bom já usado no OTLP
   `${OTLP_TRACING_ENDPOINT:...}`): `jwt.secret=${JWT_SECRET:monolito-secretario-dev-apenas-para-o-estudo-2026!}` em:
   - `auth/src/main/resources/application.properties:28` (`auth.jwt.secret`)
   - `cart/...:21`, `catalog/...:21`, `notification/...:21`, `order/...:24`, `payment/...:21` (`jwt.secret`)
   - `gateway/src/main/resources/application.properties:11` (`gateway.jwt.secret`)
2. Monólito: `monolith/.../security/TokenService.java:15` — segredo hardcoded no código
   → `@Value("${jwt.secret:...}")` (o monolito nem tem `jwt.secret` nas properties).
3. Registrar em `discussoes.md` (D-033): secrets plaintext commitados
   (`k8s/01-secret.yaml:10-15`, compose `estudo/estudo`, Grafana admin `30-observabilidade.yaml:249-250`)
   como escolha didática consciente — overlay/SOPS fica para produção.
4. `auth/.../service/AuthService.java:31-35`: `register` confia no `role` do chamador
   (default USER; chamador gRPC direto no 9090 pode se auto-declarar ADMIN) → restringir
   a whitelist `USER|ADMIN` ou documentar.
5. JDBC/ports hardcoded (itens médios 7-8 do relatório): `${DB_HOST:localhost}`,
   `${DB_PORT:...}`, portas gRPC via `${grpc.service.<svc>.port:909x}` — opcional,
   registrar se não implementar.

## Critérios de aceitação

- [ ] Nenhum segredo sem override por env (7 services + monolito).
- [ ] Secrets plaintext registrados em discussoes.md (D-033).
- [ ] `role` do register com whitelist ou documentado.
- [ ] `mvn compile` verde.

## Notas

- K8s já tem o secret (`k8s/01-secret.yaml:11` via `secretKeyRef`) — os defaults locais
  é que não aceitam env. A mudança é só defaults com fallback.
- Duplicação `JwtAuthInterceptor` (6×) e `GrpcRetry` (2×) — trade-off didático; extrair
  para módulo compartilhado fica fora do escopo (registrar se optar por manter).
