# Task 01 — Extrair auth-service

**Plano:** `.agents/plans/fase-2-extracao-auth-catalog/plano.md`
**Status:** pendente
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

- [ ] `auth-service` expõe Register/Login/Refresh/GetMe via gRPC.
- [ ] Banco próprio com `users`; Flyway cria a tabela.
- [ ] Tabela `users` removida do monólito; dados migrados.
- [ ] Monólito chama auth via gRPC com deadline.

## Notas

ADR-004 (banco por serviço) e ADR-005 (JWT). O JWT aqui alimenta a propagação que o gateway fará na Fase 4.