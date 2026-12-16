# Task 02 — Deadlines, retries e backoff

**Plano:** `.agents/plans/fase-5-endurecimento/plano.md`
**Status:** pendente
**Dependências:** 01

## Objetivo

Garantir deadline em **todas** as chamadas gRPC entre serviços e retry com backoff nas chamadas falhas.

## Passos

1. Configurar deadline (timeout) em cada client gRPC (order→catalog, order→payment, cart→order etc.).
2. Implementar retry policy com **backoff exponencial** para chamadas idempotentes/retentáveis.
3. Diferenciar erro de deadline (DEADLINE_EXCEEDED) de outros erros.
4. Testar: uma chamada lenta dispara o deadline; um retry com backoff tenta N vezes.

## Critérios de aceitação

- [ ] Toda chamada gRPC entre serviços tem deadline configurado.
- [ ] Retry com backoff funciona em chamadas retentáveis.
- [ ] DEADLINE_EXCEEDED tratado adequadamente.

## Notas

ADR-002. Critério de sucesso do plano mestre: "gRPC com deadline em todas as chamadas". Cuidado com retry em operações não idempotentes.