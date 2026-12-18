#!/usr/bin/env bash
# Limpeza dos dados criados pelos testes E2E (Fase 8 / Task 03, D-014):
# remove SOMENTE os dados taggeados pelo runId (users por e-mail, products
# por name), em cascade pelos bancos de cada serviço. Preserva o seed
# (categories + produtos de referência). Idempotente: LIKE/IN sem
# correspondência = no-op sem erro.
#
# Uso:
#   harness/cleanup.sh <runId>                 # cascade por runId
#   harness/cleanup.sh <runId> --purge-admin   # + remove e2e-admin@estudo.com
#   harness/cleanup.sh <runId> --reset-stock   # + estoque do seed ao baseline (D-015)
set -euo pipefail

HERE="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO_ROOT="$(cd "$HERE/../.." && pwd)"
# kind/kubectl ficam em .tools/bin (fora do PATH padrão da host)
export PATH="$REPO_ROOT/.tools/bin:$PATH"

NS="${E2E_K8S_NAMESPACE:-estudo}"
KUBECTL="${KUBECTL_BIN:-kubectl}"
DB_USER="estudo"
ADMIN_EMAIL="e2e-admin@estudo.com"
SEED_STOCK_BASELINE=10 # D-015

RUN_ID=""
PURGE_ADMIN=0
RESET_STOCK=0
for arg in "$@"; do
  case "$arg" in
    --purge-admin) PURGE_ADMIN=1 ;;
    --reset-stock) RESET_STOCK=1 ;;
    -*) echo "flag desconhecida: $arg" >&2; exit 1 ;;
    *)
      if [ -z "$RUN_ID" ]; then RUN_ID="$arg"; else echo "argumento extra: $arg" >&2; exit 1; fi
      ;;
  esac
done
if [ -z "$RUN_ID" ]; then
  echo "uso: cleanup.sh <runId> [--purge-admin] [--reset-stock]" >&2
  exit 1
fi
if ! [[ "$RUN_ID" =~ ^[A-Za-z0-9_-]+$ ]]; then
  echo "runId inválido: '$RUN_ID' (use alfanuméricos, - e _)" >&2
  exit 1
fi

# Executa SQL no banco do serviço e devolve o stdout (tupe, sem cabeçalho).
psql() {
  local svc="$1" sql="$2"
  "$KUBECTL" -n "$NS" exec "deploy/postgres-${svc}" -- \
    psql -U "$DB_USER" -d "${svc}_db" -t -A -F '|' -c "$sql"
}

# Ids separados por newline -> lista para IN (...) / alternância de regex.
to_csv() { tr '\n' ',' | sed 's/,$//'; }
to_pipe() { tr '\n' '|' | sed 's/|$//'; }

echo "cleanup: runId=${RUN_ID} namespace=${NS}"

# --- Capturas (ANTES dos deletes downstream — D-014) --------------------
user_ids="$(psql auth "SELECT id FROM users WHERE email LIKE 'e2e-${RUN_ID}@%';")"
if [ "$PURGE_ADMIN" = "1" ]; then
  admin_ids="$(psql auth "SELECT id FROM users WHERE email = '${ADMIN_EMAIL}';")"
  if [ -n "$admin_ids" ]; then
    if [ -n "$user_ids" ]; then user_ids="${user_ids}
${admin_ids}"; else user_ids="$admin_ids"; fi
  fi
fi

order_ids=""
if [ -n "$user_ids" ]; then
  order_ids="$(psql order "SELECT id FROM orders WHERE user_id IN ($(echo "$user_ids" | to_csv));")"
fi

# --- Deletes em cascade (catalog -> auth -> order -> cart -> payment -> notification) ---
psql catalog "DELETE FROM stock WHERE product_id IN (SELECT id FROM products WHERE name LIKE 'e2e-${RUN_ID}-%');"
psql catalog "DELETE FROM products WHERE name LIKE 'e2e-${RUN_ID}-%';"

if [ -n "$user_ids" ]; then
  users_csv="$(echo "$user_ids" | to_csv)"
  psql auth "DELETE FROM users WHERE id IN (${users_csv});"
  psql cart "DELETE FROM carts WHERE user_id IN (${users_csv});" # cascade cart_items (FK)
fi

if [ -n "$order_ids" ]; then
  orders_csv="$(echo "$order_ids" | to_csv)"
  orders_pipe="$(echo "$order_ids" | to_pipe)"
  psql order "DELETE FROM orders WHERE id IN (${orders_csv});" # cascade order_items + order_events (FK)
  psql payment "DELETE FROM payments WHERE order_id IN (${orders_csv});"
  # payload JSON sem espaços (Jackson): "order_id":<id> seguido de , ou } —
  # a alternância + [,}] ancora o match (evita prefixos, ex. 42 vs 421).
  psql notification "DELETE FROM notifications WHERE payload ~ '\"order_id\":(${orders_pipe})[,}]';"
fi

if [ "$RESET_STOCK" = "1" ]; then
  psql catalog "UPDATE stock SET quantity = ${SEED_STOCK_BASELINE} WHERE product_id IN (SELECT id FROM products WHERE name NOT LIKE 'e2e-%');"
  echo "estoque do seed restaurado ao baseline (${SEED_STOCK_BASELINE})"
fi

# --- Self-check: nada taggeado pelo runId deve sobreviver ----------------
left_users="$(psql auth "SELECT count(*) FROM users WHERE email LIKE 'e2e-${RUN_ID}@%';")"
left_products="$(psql catalog "SELECT count(*) FROM products WHERE name LIKE 'e2e-${RUN_ID}-%';")"

# Residual de orders/payments/carts/notifications (Fase 10 / task 06): são
# ligados aos ids CAPTURADOS antes dos deletes (user_ids/order_ids) — não há
# mais tag runId nas linhas. Lista vazia => nada a verificar (residual 0).
left_orders=0
left_payments=0
left_carts=0
left_notifications=0
if [ -n "$user_ids" ]; then
  users_csv="$(echo "$user_ids" | to_csv)"
  left_orders="$(psql order "SELECT count(*) FROM orders WHERE user_id IN (${users_csv});")"
  left_carts="$(psql cart "SELECT count(*) FROM carts WHERE user_id IN (${users_csv});")"
fi
if [ -n "$order_ids" ]; then
  orders_csv="$(echo "$order_ids" | to_csv)"
  orders_pipe="$(echo "$order_ids" | to_pipe)"
  left_payments="$(psql payment "SELECT count(*) FROM payments WHERE order_id IN (${orders_csv});")"
  left_notifications="$(psql notification "SELECT count(*) FROM notifications WHERE payload ~ '\"order_id\":(${orders_pipe})[,}]';")"
fi

if [ "$left_users" != "0" ] || [ "$left_products" != "0" ] || \
   [ "$left_orders" != "0" ] || [ "$left_payments" != "0" ] || \
   [ "$left_carts" != "0" ] || [ "$left_notifications" != "0" ]; then
  echo "cleanup incompleto: users=${left_users} products=${left_products} orders=${left_orders} payments=${left_payments} carts=${left_carts} notifications=${left_notifications} (runId=${RUN_ID})" >&2
  exit 1
fi
echo "cleanup completo (runId=${RUN_ID})"
