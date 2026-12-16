# Task 01 — Extrair auth-service

**Plano:** `.agents/plans/fase-2-extracao-auth-catalog/plano.md`
**Status:** concluída
**Dependências:** Fase 1 (monólito com tabela `users`)

## Objetivo

Extrair autenticação do monólito para um `auth-service` com banco próprio e API gRPC.

## Passos

1. Criar o módulo/serviço `auth-service` (Spring Boot 3 + gRPC via net.devh).
2. Provisionar um Postgres **próprio** para o serviço (container na infra) e criar a migration Flyway com a tabela `users` (id, email, password_hash, role).
3. Implementar os métodos gRPC: `Register`, `Login`, `Refresh`, `GetMe` (bcrypt para senha, JWT access/refresh, roles).
4. Remover a tabela `users` do schema do monólito e migrar os dados existentes.
5. Fazer o monólito delegar registro/login ao `auth-service` via gRPC (chamada síncrona com deadline).
6. Validar que o monólito não acessa mais o banco de auth.

## Critérios de aceitação

- [x] `auth-service` expõe Register/Login/Refresh/GetMe via gRPC.
- [x] Banco próprio com `users`; Flyway cria a tabela.
- [x] Tabela `users` removida do monólito; dados migrados.
- [x] Monólito chama auth via gRPC com deadline.

## Notas

ADR-004 (banco por serviço) e ADR-005 (JWT). O JWT aqui alimenta a propagação que o gateway fará na Fase 4.

**Execução (concluída):**
- Módulo `auth` (artifactId `auth-service`) preenchido: net.devh grpc-server-spring-boot-starter **3.1.0.RELEASE** (não 3.0.0 — a versão sem sufixo não existe no Central), spring-data-jpa + Flyway + postgres, spring-security-crypto (bcrypt) + spring-jcl, jjwt 0.12.6, protobuf-maven-plugin (protoc 3.25.5 / grpc-java 1.63.0).
- Contrato `auth.proto`: AuthService com Register/Login/Refresh/GetMe (access 1h + refresh 24h, claims email/role/type).
- Banco próprio: container `postgres-auth` (porta **5433**, DB `auth_db`) no compose (ADR-004); migration `V1__create_users.sql` (users com role).
- Monólito: tabela `users` removida via `V2__remove_users.sql` (corta FKs `carts_user_id_fkey`/`orders_user_id_fkey` antes do DROP; user_id vira coluna simples — identidade vem do JWT). `User`/`UserRepository` removidos; `AuthService` do monólito delega via gRPC blocking stub com **deadline por chamada** (2s).
- **Descoberta técnica:** `withDeadlineAfter` num stub Bean aplica um timestamp absoluto na criação → deadline "estoura" antes da chamada; o correto é aplicar por chamada.
- **Migração de dados:** bruno@ex.com (hash SHA-256 do monólito) migrado para `auth_db.users` (id=1, role USER). Login do auth-service ganhou **fallback SHA-256** (transitional) para usuários migrados; novos registros usam bcrypt (carla/dave validados).
- Validado ponta a ponta: login bruno via monólito→gRPC (token), register carla (id=2), register dave (id=3), Refresh emite novo access, GetMe retorna userId/email/role; checkout do monólito com token funciona; `users` ausente do schema do monólito.