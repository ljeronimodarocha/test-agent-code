#!/usr/bin/env bash
# ci/check-protos.sh — anti-drift de protos (.proto duplicados por modulo).
#
# Protos sao duplicados por modulo (ver .agents/docs/discussoes.md — decisao de
# duplicacao): cada servico e o DONO do seu proto; gateway/monolith/order/cart
# mantem COPIAS para compilar seus stubs gRPC. Na Fase 9 os originais
# (auth/order/payment) ganharam RPCs novos (ListUsers/ListAllOrders/ListPayments)
# e as copias ficaram defasadas. Este script compara cada copia x original e
# falha (exit 1) se o conteudo divergir.
#
# Comparacao: remove comentarios (linhas // ...) e linhas em branco — assim o
# comentario explicativo do gateway/payment.proto (D-025/task 01 da Fase 9) nao
# gera falso positivo, mas qualquer diferenca de contrato (rpc/message/field)
# detecta.
#
# Uso:
#   ci/check-protos.sh          # roda todos os pares; sai 0 se tudo alinhar
#
# Job no CI: check-protos (sem matrix) em todo push/PR.
set -uo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT"

# Normaliza: remove comentarios de linha e linhas em branco.
normalize() {
  grep -v '^[[:space:]]*//' "$1" | sed -e 's/[[:space:]]*$//' | grep -v '^[[:space:]]*$'
}

fail=0
check_pair() {
  local copy="$1" original="$2"
  if [[ ! -f "$copy" ]]; then
    echo "ERRO: copia ausente: $copy"
    fail=1
    return
  fi
  if [[ ! -f "$original" ]]; then
    echo "ERRO: original ausente: $original"
    fail=1
    return
  fi
  if ! diff -u <(normalize "$copy") <(normalize "$original") >/dev/null; then
    echo "DRIFT: $copy difere de $original:"
    diff -u <(normalize "$copy") <(normalize "$original") | sed -e 's/^/    /'
    fail=1
  else
    echo "OK:    $copy == $original"
  fi
}

# Pares (copia x original). Donos: auth, catalog, cart, order, payment, notification.
# gateway e monolith sao consumers (fachadas de transicao) e devem conhecer a
# superficie atual; order/cart tambem mantem copias de protos de vizinhos.

# gateway x donos
for proto in auth cart catalog order notification payment; do
  check_pair "gateway/src/main/proto/${proto}.proto" "${proto}/src/main/proto/${proto}.proto"
done

# order x donos (catalog, payment)
check_pair "order/src/main/proto/catalog.proto" "catalog/src/main/proto/catalog.proto"
check_pair "order/src/main/proto/payment.proto" "payment/src/main/proto/payment.proto"

# cart x dono (catalog)
check_pair "cart/src/main/proto/catalog.proto" "catalog/src/main/proto/catalog.proto"

# monolith (fachada de transicao) x donos
for proto in auth cart catalog order notification payment; do
  check_pair "monolith/src/main/proto/${proto}.proto" "${proto}/src/main/proto/${proto}.proto"
done

if [[ "$fail" -ne 0 ]]; then
  echo ""
  echo "FALHOU: ha protos defasados. Sincronize as copias com os originais"
  echo "(o servico dono e a fonte da verdade)."
  exit 1
fi

echo ""
echo "Todos os pares de protos estao alinhados."
