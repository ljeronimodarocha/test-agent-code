# Task 04 — Testes de contrato

**Plano:** `.agents/plans/fase-5-endurecimento/plano.md`
**Status:** concluída
**Dependências:** 02

## Objetivo

Validar os contratos entre serviços (`.proto`/integração) para evitar breakage silencioso.

## Passos

1. Definir a estratégia de teste de contrato (ver D-004): Pact/consumer-driven ou validação de `.proto` + testes de integração com stubs.
2. Criar testes que verificam que cada cliente gRPC respeita o `.proto` do serviço correspondente.
3. Cobrir os contratos críticos: order→catalog (ReserveStock), order→payment (Charge), cart→order (CreateOrder).
4. Rodar os testes no build e garantir que falham quando o contrato muda.

## Critérios de aceitação

- [x] Testes de contrato cobrindo os principais client↔server.
- [x] Mudança no `.proto` quebra o contrato → teste falha.
- [x] Testes integrados no build.

## Notas

D-004 (escolha da estratégia). Decidir antes de implementar (Pact é pesado; validação de proto é mais leve).

**Estrategia fechada (D-004 opcao (b)):** validacao de `.proto` + testes de integracao com stubs (Pact descartado — pesado para o estudo). Registrado em `.agents/docs/discussoes.md`.

**Implementacao (modulo `order`, que tem os protos de catalog/order/payment):**
- Dependencia de teste: `spring-boot-starter-test` (escopo `test`) no `order/pom.xml` (JUnit 5 + AssertJ). Os testes sao gRPC puros (servidor localhost em porta efemera + client stub), sem contexto Spring — nao sobem Postgres/RabbitMQ.
- `OrderToCatalogContractTest` (3 testes): round-trip real de `ReserveStock`/`ReleaseStock` (order como cliente do catalog) + descritor do `.proto` (nomes/numbers/tipos).
- `OrderToPaymentContractTest` (3 testes): round-trip real de `Charge` (com `idempotency_key`) e `Refund` (order como cliente do payment) + descritor do `.proto`.
- `OrderServerContractTest` (4 testes): round-trip real de `CreateOrder`/`GetOrder`/`ListOrders` (order como SERVIDOR — o contrato do checkout, que o gateway orquestra) + descritor do `.proto`.

**Criterio 1 (principais client↔server):** cobertos order→catalog (ReserveStock/ReleaseStock), order→payment (Charge/Refund) e o contrato do checkout CreateOrder (order-as-server). Obs.: a task lista "cart→order (CreateOrder)", mas o cart nao chama order diretamente — o checkout e orquestrado pelo gateway (cart GetCart → order CreateOrder → cart ClearCart); o contrato CreateOrder foi coberto como order-as-server.

**Criterio 2 (mudanca no `.proto` quebra → teste falha):** demonstrado na pratica — trocar o field number do `idempotency_key` no `ChargeRequest` do `payment.proto` (ordem 3 → 7, mantendo o nome para nao quebrar compilacao) fez `protoChargeRefundTemContratoEstavel` FALHAR com "field number de idempotency_key ==> expected: <3> but was: <7>" (BUILD FAILURE); ao restaurar para 3, os 10 testes voltam a passar. A validacao do descritor (nomes/numbers/tipos) e o mecanismo que detecta drift de `.proto`.

**Criterio 3 (integrados no build):** `mvn test` (raiz) roda os testes na fase `test` do build — order-service: **Tests run: 10, Failures: 0, Errors: 0**, BUILD SUCCESS. Tambem validado `mvn -pl order test` isolado.

**Sanidade:** os protos duplicados (`order/src/main/proto/payment.proto` vs `payment/src/main/proto/payment.proto`) permanecem identicos (`diff` = iguais).