# Task 02 — Propagação de JWT

**Plano:** `.agents/plans/fase-4-gateway-seguranca/plano.md`
**Status:** pendente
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

- [ ] Gateway valida JWT e devolve 401 sem token válido.
- [ ] Token propagado nos metadados gRPC.
- [ ] Interceptor de auth lê e valida o token no serviço.

## Notas

ADR-005. Reusa o lab JWT da Fase 0 (task 04). A validação final ocorre nos serviços via interceptor.