# Task 03 — Anti-drift de protos

**Plano:** `.agents/plans/fase-10-consolidacao/plano.md`
**Status:** concluída
**Dependências:** —

## Objetivo

Detecer drift entre as **cópias** de `.proto` (gateway, order, cart, monolith) e os
**originais** de cada serviço, que já divergiu na Fase 9 (`monolith/{auth,order,payment}.proto`
e `order/payment.proto` sem os RPCs novos).

## Passos

1. Criar `ci/check-protos.sh`: para cada par (cópia × original) conhecido, comparar o
   **conteúdo sem comentários** (normalizar removendo `// ...` e linhas em branco) e
   reportar divergência com exit != 0. Pares:
   - `gateway/src/main/proto/{auth,cart,catalog,order,notification}.proto` × originais dos serviços.
   - `gateway/src/main/proto/payment.proto` × `payment/src/main/proto/payment.proto`.
   - `order/src/main/proto/{catalog,payment}.proto` × originais.
   - `cart/src/main/proto/catalog.proto` × original.
   - `monolith/src/main/proto/{auth,cart,catalog,order,notification,payment}.proto` × originais.
2. Alinhar as cópias defasadas para passar no check:
   - `monolith/src/main/proto/{auth,order,payment}.proto`: sincronizar com os originais
     (adicionar `ListUsers`/`ListAllOrders`/`ListPayments` + messages) — o monólito é
     fachada de transição e deve conhecer a superfície atual.
   - `order/src/main/proto/payment.proto`: sincronizar com o original do payment.
   - (Se a normalização ignorar comentários, o comentário extra do `gateway/payment.proto`
     não quebra o check.)
3. Adicionar um job `check-protos` ao workflow `ci-per-service.yml` (roda em todo PR/push,
   sem matrix) que executa o script.
4. Validar: rodar `ci/check-protos.sh` (deve passar após o alinhamento); induzir drift
   temporário e confirmar que falha; depois reverter.

## Critérios de aceitação

- [x] `ci/check-protos.sh` existe e compara cópias × originais ignorando comentários.
- [x] Passa no estado atual após alinhar `monolith/{auth,order,payment}.proto` e `order/payment.proto`.
- [x] Job `check-protos` no workflow executa o script em PR/push.
- [x] Check falha com drift induzido (validado) e volta a passar após reverter.

## Notas

**Evidências (validado):**
- `ci/check-protos.sh` criado: normaliza (remove `//` e linhas em branco) e compara
  cada par cópia × original; pares = gateway × 6 donos, order × {catalog,payment},
  cart × catalog, monolith × 6 donos. Sai 1 se qualquer par divergir.
- Alinhamento (sincronização das cópias defasadas com os originais, pacotes idênticos):
  - `order/src/main/proto/payment.proto` += `ListPayments` + messages.
  - `monolith/src/main/proto/{auth,order,payment}.proto` += `ListUsers`/`ListAllOrders`/
    `ListPayments` + messages (fachada de transição conhece a superfície atual da Fase 9).
- Job `check-protos` no workflow (sem matrix, roda em todo push/PR) executa o script.
- Validação: `bash ci/check-protos.sh` → exit 0 (tudo alinhado); drift induzido
  (`sed -i /ListPayments/d` em `order/payment.proto`) → exit 1; reverter → exit 0.
  `mvn -pl monolith,order,payment,gateway compile` → exit 0. `yaml.safe_load` OK;
  `bash -n` OK.
- Observação: o 1º restore do teste de drift usou o backup antigo (já defasado) e
  re-sincronizei com o original — o check ficou verde no estado final.

- Alternativa (módulo Maven compartilhado de protos) é mais limpa, mas muda o build de
  todos os serviços — fora do escopo desta fase; registrada como questão aberta nas Notas
  da Fase 10 (discussoes) se quiser evoluir.
- O check por conteúdo-sem-comentários evita falso positivo do comentário explicativo do
  `gateway/payment.proto` (D-025/task 01 da Fase 9).