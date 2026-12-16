# Task 01 — Gateway REST→gRPC

**Plano:** `.agents/plans/fase-4-gateway-seguranca/plano.md`
**Status:** pendente
**Dependências:** Fase 3 (serviços com gRPC)

## Objetivo

Criar o API Gateway (Spring Cloud Gateway) que traduz REST externo em chamadas gRPC internas.

## Passos

1. Criar o módulo/serviço `gateway` (Spring Cloud Gateway).
2. Definir rotas REST → serviços (ex.: `/auth/*`, `/catalog/*`, `/cart/*`, `/order/*`).
3. Implementar a tradução REST→gRPC (adapter que converte request REST em chamada gRPC ao serviço correspondente).
4. Subir o gateway e validar que uma chamada REST chega ao serviço via gRPC.

## Critérios de aceitação

- [ ] Gateway sobe e roteia as rotas definidas.
- [ ] Uma chamada REST externa é atendida via gRPC interno.
- [ ] Resposta gRPC é convertida de volta para REST.

## Notas

ADR-002. O gateway é a única borda REST; interno é todo gRPC. A tradução é o ponto chave desta task.