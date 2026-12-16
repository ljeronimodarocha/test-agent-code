# Task 04 — Lab JWT

**Plano:** `.agents/plans/fase-0-fundacoes/plano.md`
**Status:** concluída
**Dependências:** 01

## Objetivo

Validar o padrão de autenticação: emitir JWT (access/refresh) e validar num segundo "serviço", simulando a propagação via metadata.

## Passos

1. Criar um utilitário/módulo que emite access e refresh token (claims: sub, roles, exp).
2. Criar um endpoint/fluxo de "login" que devolve os tokens (bcrypt para a senha de exemplo).
3. Criar um validador que verifica assinatura e expiração.
4. Simular a propagação: colocar o token num header/metadata e validá-lo no "segundo serviço".
5. Testar: token válido passa; token expirado/assinatura inválida falha.

## Critérios de aceitação

- [x] Emissão de access/refresh funcionando.
- [x] Validação de assinatura e expiração funcionando.
- [x] Demonstração de propagação (token lido e validado fora do emissor).

## Notas

ADR-005. Na Fase 4 isso vira a validação no gateway + propagação em metadata gRPC.

**Execução (concluída):**
- Módulo `jwt-lab` no mono-repo: jjwt **0.12.6** (HS256) + `spring-security-crypto` (bcrypt) + `spring-jcl` (commons-logging em runtime).
- `TokenService`: emite access (15 min) e refresh (7 dias) com claims `sub`, `roles`, `type`, `exp`, `iat`, `iss`, `jti`; `validate()` checa assinatura + expiração.
- `JwtLabMain` rodou todos os cenários: login bcrypt ✓; emissão access/refresh com claims ✓; propagação em metadata `authorization: Bearer <token>` validada por um "segundo serviço" ✓; token expirado → `ExpiredJwtException` ✓; payload adulterado → `SignatureException` ✓.
- APIs do jjwt 0.12 confirmadas via javap (`Keys.hmacShaKeyFor` → `javax.crypto.SecretKey`; `verifyWith`; `parseSignedClaims`).