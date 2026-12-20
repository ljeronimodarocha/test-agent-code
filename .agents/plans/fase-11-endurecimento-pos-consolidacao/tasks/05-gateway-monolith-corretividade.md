# Task 05 — Gateway checkout + erros do monólito

**Plano:** `.agents/plans/fase-11-endurecimento-pos-consolidacao/plano.md`
**Status:** pendente
**Dependências:** —

## Objetivo

Dois bugs de corretividade: (1) checkout do gateway — `clearCart` falha **depois** do
`CreateOrder` CONFIRMED e propaga erro (carrinho cheio, pedido existe, retry duplica);
(2) monólito achata **todo** erro gRPC em 400 (UNAVAILABLE/DEADLINE viram "Bad Request").

## Passos

1. `gateway/.../adapter/OrderAdapter.java:77-90`: tratar `clearCart` pós-CONFIRMED como
   **best-effort** (log.warn + resposta de sucesso, pedido já confirmado) OU expor
   idempotency key no `CreateOrderRequest` para o retry não duplicar. Escolher uma e
   registrar o motivo (tendência: best-effort, menor mudança).
2. Monólito — `monolith/.../service/AuthService.java:40-43,55-58`,
   `service/OrderService.java:109`, `service/CatalogService.java:92`: mapear
   `StatusRuntimeException` **preservando o código** (UNAVAILABLE/DEADLINE → 503, como o
   gateway já faz em `statusOf`) em vez de `IllegalArgumentException` → 400.
   `monolith/.../web/ApiExceptionHandler.java:14-16` passa a mapear corretamente.
3. Validar: teste unitário do mapeamento de erro (UNAVAILABLE → 503) + E2E fluxo feliz.

## Critérios de aceitação

- [ ] `clearCart` falha pós-CONFIRMED não perde o pedido (best-effort ou idempotency).
- [ ] Monólito: erro de transporte (UNAVAILABLE/DEADLINE) ≠ 400 (→ 503).
- [ ] `mvn test` do gateway/monolith verde; E2E fluxo-feliz verde.

## Notas

- O monólito é módulo de referência (Fase 1, "descartável" segundo D-001) — a correção
  é de corretividade, não de arquitetura. Se o monólito sair do escopo do CI (D-029),
  a correção ainda vale (superfície didática).
- Related: D-025 (checkout orquestrado no gateway — decisão fechada, não reabrir).
