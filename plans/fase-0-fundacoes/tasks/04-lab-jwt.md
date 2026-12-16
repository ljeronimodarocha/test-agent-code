# Task 04 — Lab JWT

**Plano:** `plans/fase-0-fundacoes/plano.md`
**Status:** pendente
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

- [ ] Emissão de access/refresh funcionando.
- [ ] Validação de assinatura e expiração funcionando.
- [ ] Demonstração de propagação (token lido e validado fora do emissor).

## Notas

ADR-005. Na Fase 4 isso vira a validação no gateway + propagação em metadata gRPC.