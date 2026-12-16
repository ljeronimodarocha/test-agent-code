# Task 02 — Deadlines, retries e backoff

**Plano:** `.agents/plans/fase-5-endurecimento/plano.md`
**Status:** concluída
**Dependências:** 01

## Objetivo

Garantir deadline em **todas** as chamadas gRPC entre serviços e retry com backoff nas chamadas falhas.

## Passos

1. Configurar deadline (timeout) em cada client gRPC (order→catalog, order→payment, cart→order etc.).
2. Implementar retry policy com **backoff exponencial** para chamadas idempotentes/retentáveis.
3. Diferenciar erro de deadline (DEADLINE_EXCEEDED) de outros erros.
4. Testar: uma chamada lenta dispara o deadline; um retry com backoff tenta N vezes.

## Critérios de aceitação

- [x] Toda chamada gRPC entre serviços tem deadline configurado.
- [x] Retry com backoff funciona em chamadas retentáveis.
- [x] DEADLINE_EXCEEDED tratado adequadamente.

## Notas

ADR-002. Critério de sucesso do plano mestre: "gRPC com deadline em todas as chamadas". Cuidado com retry em operações não idempotentes.

**Evidências (2026-12-16):**

- **Deadlines (critério 1):** todas as chamadas gRPC entre serviços têm deadline por chamada — gateway→auth/catalog/cart/order/notification (2s; CreateOrder 4s), order→catalog/payment (2s), cart→catalog (2s). Monólito mantém os deadlines existentes (legado, fora do escopo). 41 pontos de `withDeadlineAfter` no repo.
- **Retry com backoff (critério 2):**
  - `GrpcRetry` (novos, em order e cart): backoff exponencial 200ms→400ms com jitter, 3 tentativas no total, retenta SOMENTE `UNAVAILABLE`. Enroladas na saga (reserveStock/charge/releaseStock/refund) e no snapshot do cart→catalog.
  - Gateway: `grpcCall` em `AbstractRestAdapter` — reactor `Retry.backoff` (2 retentativas = 3 tentativas, jitter 0.5, filtro `UNAVAILABLE`, `onRetryExhaustedThrow` propaga a falha original para o mapeamento central). Aplicado aos 17 pontos de chamada dos 5 adapters.
  - **Teste A (order):** payment derrubado → charge do pedido 35 falha `UNAVAILABLE` → logs `tentativa 1 de 3; retry em 200ms` e `tentativa 2 de 3; retry em 400ms` (intervalos ~243ms confirmam o backoff) → compensação → CANCELLED.
  - **Teste C (gateway):** catalog derrubado → GET /products → 2 retentativas logadas (`tentativa 1/2 de 3`) → **503** "UNAVAILABLE".
- **DEADLINE_EXCEEDED (critério 3):** não é retentado. **Teste B:** payment com atraso máximo 10000ms (> deadline 2s) → charge do pedido 38 estoura → log `estourou o deadline (DEADLINE_EXCEEDED) — sem retry` → compensação → CANCELLED. A borda mapeia `UNAVAILABLE`/`DEADLINE_EXCEEDED` → 503 (central, no `GrpcBridge`).
- **Segurança do retry em mutações** (aviso da task): retenta-se só `UNAVAILABLE` (falha de transporte — a chamada NÃO foi processada pelo servidor), logo mutações (ReserveStock/ReleaseStock/Refund/CreateOrder/AddItem) são seguras; Charge é idempotente pela idempotency key (ADR-007/D-003).
- **Detalhe de API:** o `maxAttempts` do `Retry.backoff` do reactor conta as RETENTATIVAS (não o total) — por isso `RETRY_MAX_RETRIES=2` no gateway = 3 tentativas, alinhado com `GrpcRetry`.
- **Regressão:** checkout → pedido 39 CONFIRMED; GET /products, /orders, /notifications → 200; health dos 7 serviços OK.