# Task 04 — Logging estruturado + mapeamento de erro do bridge

**Plano:** `.agents/plans/fase-10-consolidacao/plano.md`
**Status:** pendente
**Dependências:** —

## Objetivo

Trocar os `System.out.println` em código de **serviço** por SLF4J (logs estruturados já
configurados via logback), e corrigir o mapeamento de `FAILED_PRECONDITION` no gateway
(hoje cai em 500; deve ser um código de "estado inválido").

## Passos

1. Substituir `System.out.println` por um `Logger` (SLF4J) nos arquivos de serviço:
   - `payment/.../service/PaymentService.java` (linhas ~60, 71, 82, 109).
   - `notification/.../service/NotificationService.java` (linha ~57).
   - `order/.../service/OrderService.java` (linhas ~160, 177, 188 — saga/compensação).
   - `cart/.../job/CartCleanupJob.java` (linha ~30).
   - Manter o texto das mensagens; usar `log.info(...)` (ou `log.warn` para falhas de
     compensação — decisão: falha de `ReleaseStock`/`Refund` = `warn`, pois é best-effort).
   - **Não** tocar nos labs (`grpc-lab`, `jwt-lab`, `rabbitmq-lab`) nem em `.agents/load-tests`
     — são mains didáticos de console.
2. No `gateway/.../bridge/GrpcBridge.java` (`statusOf`): mapear `FAILED_PRECONDITION`
   para `HttpStatus.UNPROCESSABLE_ENTITY` (422) em vez do `default → 500`.
3. Validar: `mvn -q -pl payment,notification,order,cart,gateway compile` (sem erro);
   confirmar que não restou `System.out` nos serviços (`grep`).

## Critérios de aceitação

- [ ] Nenhum `System.out.println` em `payment/notification/order/cart` (serviços).
- [ ] Falhas de compensação da saga usam `log.warn` (não `println`).
- [ ] `FAILED_PRECONDITION` → 422 no `GrpcBridge` (não 500).
- [ ] `mvn compile` dos módulos alterados passa.
- [ ] Labs e load-tests permanecem com console (fora do escopo).

## Notas

- O MDC `requestId` já existe por serviço; o log estruturado (logback JSON) será
  consistente com o padrão da Fase 5/Task 03 (observabilidade).
- `FAILED_PRECONDITION` em gRPC = "estado inválido" (ex.: carrinho vazio no checkout,
  estoque insuficiente); 422 é o paridade REST correta. O cliente (UI) já mostra
  `err.message`, então a mudança é só o código de status.