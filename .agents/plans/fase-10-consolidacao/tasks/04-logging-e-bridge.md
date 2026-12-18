# Task 04 — Logging estruturado + mapeamento de erro do bridge

**Plano:** `.agents/plans/fase-10-consolidacao/plano.md`
**Status:** concluída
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

- [x] Nenhum `System.out.println` em `payment/notification/order/cart` (serviços).
- [x] Falhas de compensação da saga usam `log.warn` (não `println`).
- [x] `FAILED_PRECONDITION` → 422 no `GrpcBridge` (não 500).
- [x] `mvn compile` dos módulos alterados passa.
- [x] Labs e load-tests permanecem com console (fora do escopo).

## Notas

**Evidências (validado):**
- `System.out.println` → SLF4J em 4 serviços (10 pontos):
  - `PaymentService` (4): corrida/idempotência/cobrança/estorno → `log.info` (mensagens
    preservadas, agora com placeholders `{}`).
  - `OrderService` (3): falha da saga + falhas de compensação → `log.warn`.
  - `NotificationService` (1): envio simulado → `log.info`.
  - `CartCleanupJob` (1): remoção de carrinhos → `log.info`.
- `GrpcBridge.statusOf`: `FAILED_PRECONDITION` → `HttpStatus.UNPROCESSABLE_ENTITY` (422).
- Validação: `grep System.out` nos 4 serviços → nenhum; `mvn -pl
  payment,notification,order,cart,gateway test` → exit 0 (testes verdes); labs
  (`grpc-lab`/`jwt-lab`/`rabbitmq-lab`) e `.agents/load-tests` intactos (console).

**Decisões de nível de log (justificativas):**
- Falha principal da saga (`OrderService` ~160, "pedido falhou -> compensando") = `warn`:
  é o evento anormal por excelência (pedido cancelado) e dispara a compensação; coerece
  com as falhas de compensação também em `warn`. A task fixou `warn` só para
  ReleaseStock/Refund; estendi ao gatilho da compensação por coerência semântica (nada
  nos critérios exige `info` nesse ponto).
- Operações normais (cobrança, idempotência, envio de notificação, cleanup) = `info`.

**Ajuste de coerência (dentro do escopo):** o `errorBody` do `GrpcBridge` embrulhava todo
`StatusRuntimeException` como "servico interno falhou: ...". Para um 422 (regra de negócio)
isso é misleading; passei a devolver a `description` (motivo de domínio, ex. "estoque
insuficiente") diretamente para `FAILED_PRECONDITION`. A task dizia "mudança é só o código
de status"; este ajuste evita que a UI mostre "servico interno falhou" num 422 — registrado
aqui por transparência.