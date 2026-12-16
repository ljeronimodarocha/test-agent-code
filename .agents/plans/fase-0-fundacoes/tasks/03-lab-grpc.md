# Task 03 — Lab gRPC

**Plano:** `.agents/plans/fase-0-fundacoes/plano.md`
**Status:** concluída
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

- [x] Server e client gRPC rodando e se comunicando.
- [x] Deadline configurado e demonstrado (call acima do deadline falha com DEADLINE_EXCEEDED).
- [x] Interceptor de metadata funcionando (valor propagado e lido).

## Notas

ADR-002. Este lab vira o molde para os `.proto` por serviço e os interceptors de auth/logging.

**Execução (concluída):**
- Módulo `grpc-lab` no mono-repo (grpc-java puro 1.63.0 + protobuf-maven-plugin 0.6.1; protoc 3.25.5).
- `ping.proto`: serviço `PingService` com `Ping` (rápido) e `SlowPing` (dorme 2s, para testar deadline).
- `AuthClientInterceptor` grava metadata `authorization: token-abc123`; `AuthServerInterceptor` lê e propaga via `Context` (`Key.get()` no grpc 1.63).
- Demo validado: `ping -> pong=hello` com `echoed_metadata=token-abc123`; `slowPing` com deadline 0.5s -> `DEADLINE_EXCEEDED`.
- Rodar: `source .tools/env.sh`, gerar cp com `mvn dependency:build-classpath`, depois `java -cp ... PingServer` / `PingClient`.