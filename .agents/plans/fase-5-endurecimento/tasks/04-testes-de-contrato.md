# Task 04 — Testes de contrato

**Plano:** `.agents/plans/fase-5-endurecimento/plano.md`
**Status:** pendente
**Dependências:** 02

## Objetivo

Validar os contratos entre serviços (`.proto`/integração) para evitar breakage silencioso.

## Passos

1. Definir a estratégia de teste de contrato (ver D-004): Pact/consumer-driven ou validação de `.proto` + testes de integração com stubs.
2. Criar testes que verificam que cada cliente gRPC respeita o `.proto` do serviço correspondente.
3. Cobrir os contratos críticos: order→catalog (ReserveStock), order→payment (Charge), cart→order (CreateOrder).
4. Rodar os testes no build e garantir que falham quando o contrato muda.

## Critérios de aceitação

- [ ] Testes de contrato cobrindo os principais client↔server.
- [ ] Mudança no `.proto` quebra o contrato → teste falha.
- [ ] Testes integrados no build.

## Notas

D-004 (escolha da estratégia). Decidir antes de implementar (Pact é pesado; validação de proto é mais leve).