# Task 03 — Lab gRPC

**Plano:** `plans/fase-0-fundacoes/plano.md`
**Status:** pendente
**Dependências:** 01

## Objetivo

Validar o padrão de comunicação síncrona: um `.proto` de exemplo, server e client gRPC com **deadline** e **interceptor de metadata**.

## Passos

1. Criar um `.proto` de exemplo (ex.: `helloworld.proto` ou um `ping/pong` do domínio).
2. Configurar geração de stubs no build (grpc-java / net.devh).
3. Implementar um server gRPC que expõe um método simples.
4. Implementar um client que chama o server com **deadline** configurado.
5. Adicionar um interceptor que lê/grava metadata (simular propagação de JWT).
6. Testar client ↔ server localmente e observar o deadline disparando em um call lento.

## Critérios de aceitação

- [ ] Server e client gRPC rodando e se comunicando.
- [ ] Deadline configurado e demonstrado (call acima do deadline falha com DEADLINE_EXCEEDED).
- [ ] Interceptor de metadata funcionando (valor propagado e lido).

## Notas

ADR-002. Este lab vira o molde para os `.proto` por serviço e os interceptors de auth/logging.