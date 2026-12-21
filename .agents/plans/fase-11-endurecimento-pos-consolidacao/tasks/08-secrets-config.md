# Task 08 — Secrets e configuração

**Plano:** `.agents/plans/fase-11-endurecimento-pos-consolidacao/plano.md`
**Status:** concluída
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

- [x] Nenhum segredo sem override por env (7 services + monolito).
- [x] Secrets plaintext registrados em discussoes.md (D-033).
- [x] `role` do register com whitelist ou documentado.
- [x] `mvn compile` verde.

## Notas

**Evidências (validado):**
- **Passo 1 (JWT secret com override por env):** os 7 services agora usam
  `auth.jwt.secret=${JWT_SECRET:...}` / `jwt.secret=${JWT_SECRET:...}` /
  `gateway.jwt.secret=${JWT_SECRET:...}` com o mesmo fallback didático (precedente
  OTLP `${OTLP_TRACING_ENDPOINT:...}`). Verificado no jar do pod de auth (kubectl cp +
  unzip): `auth.jwt.secret=${JWT_SECRET:monolito-secretario-dev-apenas-para-o-estudo-2026!}`
  — bate com o local. O k8s já injeta `AUTH_JWT_SECRET` via secretKeyRef (relaxed
  binding sobrescreve a property), então o mecanismo de produção continua funcionando.
- **Passo 2 (monolito):** `TokenService` passa a receber o segredo por construtor com
  `@Value("${jwt.secret:monolito-secretario-dev-apenas-para-o-estudo-2026!}")` (era
  String hardcoded). `jwt.secret=${JWT_SECRET:...}` adicionado ao
  `monolith/application.properties` (mesmo padrão dos 7 services).
- **Passo 3 (D-033):** atualizado em `discussoes.md` — o "ponto frágil real" (jwt-secret
  idêntico nos 7 services + monolito hardcoded) foi mitigado; os demais plaintext
  (db/rabbitmq/Grafana) seguem como escolha didática documentada; gitleaks fica na
  task 13. D-033 continua **Aberto** (tendência (a)+(c)).
- **Passo 4 (whitelist de role):** `AuthService.normalizeRole` — apenas `USER|ADMIN`
  (trim + upper); null/vazio/invalido → `USER`. Observação registrada no javadoc:
  chamador gRPC direto ainda pode se auto-declarar ADMIN (inerente ao registro sem
  gateway). **Validação:** verificação por reflexão contra os classes compilados —
  11 casos verdes (null/vazio → USER; user/User → USER; admin/ADMIN/" Admin " → ADMIN;
  SUPERADMIN/MODERADOR/"superadmin " → USER). Runtime via gateway: register sem role →
  USER (o gateway nem lê `role` do corpo — só email/password, confirmando que o caminho
  normal já era USER). Deploy isolado do auth (health 200; D-034 aplicado).
- **Passo 5 (JDBC/portas — registrado, não implementado):** hosts gRPC já são
  configuráveis (`@Value("${grpc.service.<svc>.host:localhost}")` + env do k8s) e o
  datasource é sobrescrito no k8s via `SPRING_DATASOURCE_URL`. As **portas** (9090-9095
  gRPC; 5432-5438 postgres) permanecem fixas por design — estão documentadas nos
  comments do `GrpcClientConfig` e dos properties; override por env fica fora do escopo
  (nenhum consumer exige porta diferente hoje).
- **`mvn compile`:** exit 0 (repo inteiro, incluindo monolito + auth alterados).
- K8s já tem o secret (`k8s/01-secret.yaml` via `secretKeyRef`) — os defaults locais
  é que não aceitam env. A mudança é só defaults com fallback.
- Duplicação `JwtAuthInterceptor` (6×) e `GrpcRetry` (2×) — trade-off didático; extrair
  para módulo compartilhado fica fora do escopo (registrar se optar por manter).
