# Task 11 — Testes de contrato estendidos

**Plano:** `.agents/plans/fase-11-endurecimento-pos-consolidacao/plano.md`
**Status:** concluída
**Dependências:** —

## Objetivo

Os testes de contrato (Fase 5 / Task 04) cobrem **só o lado do order** (order→catalog,
order→payment, CreateOrder no server). Estender o padrão fake-on-localhost + assert de
descritor para **cart→catalog** e **gateway→6 serviços** (maior superfície de consumo do
sistema, zero cobertura hoje). Adicionar asserts comportamentais nos fakes.

## Passos

1. Padrão existente: `order/src/test/java/com/estudo/order/contract/{OrderServerContractTest,OrderToCatalogContractTest,OrderToPaymentContractTest}.java`
   — servidor localhost + client stub + validação do descritor `.proto` (nomes/números/
   tipos dos campos via `assertField`).
2. **cart→catalog**: novo teste no módulo `cart` (AddItem consome catalog.proto —
   `ci/check-protos.sh` confirma o par). Fake de catalog no localhost + assert de
   descritor.
3. **gateway→6 serviços** (auth, cart, catalog, order, notification, payment): testes de
   contrato no módulo `gateway` — fakes + assert de descritor por serviço.
4. Asserts **comportamentais** nos fakes: hoje `OrderToPaymentContractTest` usa fake que
   sempre retorna `deduplicated=true` (valida só o descritor, não o comportamento de
   deduplicação) — adicionar asserts de deduplicação real (mesma key → mesma resposta).
5. Validar: drift induzido no `.proto` → teste quebra (exit != 0); reverter → verde.

## Critérios de aceitação

- [x] Contrato cart→catalog coberto (fake + descritor).
- [x] Contrato gateway→6 serviços coberto (fake + descritor por serviço).
- [x] Asserts comportamentais (dedup real) nos fakes.
- [x] Drift de `.proto` em cart/gateway quebra o teste; `mvn test` verde.

## Notas

- `ci/check-protos.sh` já compara cópias × originais (anti-drift textual) — esta task é
  a camada de **comportamento/contrato** (round-trip gRPC real), complementar.
- Related: task 10 (unitários) e task 04 (estoque atômico — contrato ReserveStock).

### Evidências (2026-12-21)

**cart→catalog (critério 1):**
- `cart/pom.xml`: `spring-boot-starter-test` (escopo test).
- `cart/src/test/java/com/estudo/cart/contract/CartToCatalogContractTest` (2 testes):
  fake de catalog em localhost + client stub; cobre o RPC que o AddItem consome para o
  snapshot de nome/preço (`GetProduct`) — round-trip do payload (id/name/price) + assert
  de descritor (GetProductRequest.id, GetProductResponse.product, Product id/name/
  description/price/category/stock).

**gateway→6 serviços (critério 2):** `gateway/src/test/java/com/estudo/gateway/contract/`
com `ContractSupport` (assertField compartilhado) + 6 testes, um por serviço consumido
pelos adapters (RPCs mapeados em `GrpcClientConfig`/adapters):
- `GatewayToAuthContractTest` (5): Register, Login, Refresh, ListUsers + descritor.
- `GatewayToCatalogContractTest` (6): ListProducts, GetProduct, CreateProduct,
  UpdateProduct, DeleteProduct + descritor (Product/ListProducts*/Create*/Update*/Delete*).
- `GatewayToCartContractTest` (5): GetCart, AddItem, RemoveItem, ClearCart + descritor
  (CartItem/Cart/GetCart*/AddItem*/RemoveItem*/ClearCart*).
- `GatewayToOrderContractTest` (5): CreateOrder, ListOrders, GetOrder, ListAllOrders +
  descritor (OrderItem/Order/Create*/Get*/ListOrders*/ListAllOrders*).
- `GatewayToPaymentContractTest` (2): ListPayments (area admin) + descritor (Payment/
  ListPaymentsResponse).
- `GatewayToNotificationContractTest` (2): ListNotifications + descritor (NotificationRecord/
  ListNotifications*).
Cada teste sobe servidor fake em localhost (`ServerBuilder.forPort(0)`), faz a chamada
real com deadline e valida o round-trip do payload + o descritor.

**Asserts comportamentais — dedup real (critério 3):**
- `OrderToPaymentContractTest`: `FakePaymentServer` tornado **stateful por
  idempotency_key** (Map<String,Payment>): 1ª cobrança com a key → `deduplicated=false`;
  2ª com a MESMA key → devolve o MESMO pagamento (`deduplicated=true`, mesmo id/amount/
  status/key). Novos testes: `deduplicacaoRealMesmaKeyRetornaMesmaResposta` e
  `keysDistintasCobramEntidadesDistintas`. `chargeRespeitaContrato` ajustado (1ª = não
  dedup). Cobre o comportamento real de deduplicação (D-003), não só o descritor.

**Drift de `.proto` (critério 4) — experimento real:**
- cart: `GetProductRequest.id` `int64=1` → `int64=2` → `mvn -pl cart test` FALHOU
  (`field number de id ==> expected: <1> but was: <2>`); revertido → verde.
- gateway: `ListPaymentsResponse.payments` `=1` → `=2` → `mvn -pl gateway test` FALHOU
  (`field number de payments ==> expected: <1> but was: <2>`); revertido → verde.
- (Nota: drift de TIPO `int64`→`int32` quebraria a compilação, pois o código usa `long`;
  por isso o drift demonstrado usa mudança de número, que mantém a API Java e quebra só o
  assert de descritor.)

**Validação final:**
- `ci/check-protos.sh`: todos os pares de protos alinhados (drift revertido).
- `mvn -pl cart,gateway,order,catalog,auth,payment test` → **BUILD SUCCESS**; totals:
  auth 18, catalog 7, cart 2, order 15, payment 4, gateway 35 = **81 testes, 0 falhas**.

**Total de testes de contrato no repositório:** order 12 (4+3+5) + cart 2 + gateway 25 =
39 (antes desta task: 10 — só os 3 arquivos do order; order ganhou +2 da dedup real).