# Task 11 — Testes de contrato estendidos

**Plano:** `.agents/plans/fase-11-endurecimento-pos-consolidacao/plano.md`
**Status:** pendente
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

- [ ] Contrato cart→catalog coberto (fake + descritor).
- [ ] Contrato gateway→6 serviços coberto (fake + descritor por serviço).
- [ ] Asserts comportamentais (dedup real) nos fakes.
- [ ] Drift de `.proto` em cart/gateway quebra o teste; `mvn test` verde.

## Notas

- `ci/check-protos.sh` já compara cópias × originais (anti-drift textual) — esta task é
  a camada de **comportamento/contrato** (round-trip gRPC real), complementar.
- Related: task 10 (unitários) e task 04 (estoque atômico — contrato ReserveStock).
