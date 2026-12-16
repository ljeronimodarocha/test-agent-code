#!/usr/bin/env bash
# Harness da stack de teste (Fase 8 / Task 02, D-011): sobe/verifica o cluster
# kind `estudo`, seed do usuário ADMIN (D-012), port-forward do gateway 8088
# e teardown (encerra o port-forward + restaura o estado determinístico).
#
# Uso:
#   harness/stack.sh up [runId]    # verifica cluster, seed ADMIN, port-forward + health 200; cleanup baseline do runId (opcional)
#   harness/stack.sh down [runId]  # cleanup do runId (opcional) + encerra o port-forward (PID) + restaura estado
set -euo pipefail

HERE="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO_ROOT="$(cd "$HERE/../.." && pwd)"
# kind/kubectl ficam em .tools/bin (fora do PATH padrão da host)
export PATH="$REPO_ROOT/.tools/bin:$PATH"

NS="${E2E_K8S_NAMESPACE:-estudo}"
KUBECTL="${KUBECTL_BIN:-kubectl}"
PID_FILE="$HERE/.port-forward.pid"
LOG_FILE="$HERE/.port-forward.log"
GATEWAY_URL="http://localhost:8088"

# runId opcional (D-014): cleanup.sh roda antes (baseline) e depois (teardown)
# da execução da suíte. Vazio = stack sem limpeza (manuseio manual).
RUN_ID="${2:-}"

# Seed do ADMIN (D-012): senha fixa — MESMA de ADMIN_PASSWORD em
# e2e/helpers/data.ts (o login do helper adminClient depende disso).
ADMIN_EMAIL="e2e-admin@estudo.com"
ADMIN_PASSWORD="e2e-admin-password"

# Os 15 deployments da stack (Fase 6): gateway + 6 serviços + 6 bancos + broker/cache.
DEPLOYMENTS=(gateway auth catalog cart order payment notification \
  postgres-auth postgres-catalog postgres-cart postgres-order postgres-payment \
  postgres-notification rabbitmq redis)

require_cluster() {
  if ! kind get clusters 2>/dev/null | grep -qx "estudo"; then
    echo "cluster kind 'estudo' ausente. Crie com: kind create cluster --name estudo" >&2
    exit 1
  fi
  if ! "$KUBECTL" cluster-info >/dev/null 2>&1; then
    echo "kubectl não alcançou o cluster (contexto: $("$KUBECTL" config current-context 2>/dev/null || echo '?'))" >&2
    exit 1
  fi
}

check_deployments() {
  local missing=0 d want avail
  for d in "${DEPLOYMENTS[@]}"; do
    want="$("$KUBECTL" -n "$NS" get deployment "$d" -o jsonpath='{.spec.replicas}' 2>/dev/null || true)"
    if [ -z "$want" ]; then
      echo "deployment ausente no namespace $NS: $d" >&2
      missing=1
      continue
    fi
    avail="$("$KUBECTL" -n "$NS" get deployment "$d" -o jsonpath='{.status.availableReplicas}' 2>/dev/null || true)"
    if [ "$avail" != "$want" ]; then
      echo "deployment $d indisponível: available=$avail want=$want" >&2
      missing=1
    fi
  done
  if [ "$missing" -ne 0 ]; then
    echo "stack incompleta — aplique os manifests de k8s/ (Fase 6) antes dos testes" >&2
    exit 1
  fi
  echo "stack OK: ${#DEPLOYMENTS[@]} deployments disponíveis"
}

# Seed ADMIN via psql (bcrypt gerado com bcryptjs no setup; idempotente via
# ON CONFLICT DO NOTHING — D-012, não toca o código da Fase 4).
seed_admin() {
  local hash role
  hash="$(cd "$REPO_ROOT/e2e" && node -e "process.stdout.write(require('bcryptjs').hashSync('${ADMIN_PASSWORD}', 10))")"
  "$KUBECTL" -n "$NS" exec deploy/postgres-auth -- psql -U estudo -d auth_db -c \
    "INSERT INTO users (email, password_hash, role) VALUES ('${ADMIN_EMAIL}', '${hash}', 'ADMIN') ON CONFLICT (email) DO NOTHING;" \
    >/dev/null
  role="$("$KUBECTL" -n "$NS" exec deploy/postgres-auth -- psql -U estudo -d auth_db -t -A -c \
    "SELECT role FROM users WHERE email = '${ADMIN_EMAIL}'")"
  if [ "$role" != "ADMIN" ]; then
    echo "seed do ADMIN falhou (role=${role:-ausente})" >&2
    exit 1
  fi
  echo "ADMIN seed ok: ${ADMIN_EMAIL} (role=ADMIN, ON CONFLICT DO NOTHING)"
}

start_port_forward() {
  if [ -f "$PID_FILE" ] && kill -0 "$(cat "$PID_FILE")" 2>/dev/null; then
    echo "port-forward já ativo (pid $(cat "$PID_FILE"))"
    return 0
  fi
  # O gateway é ClusterIP -> port-forward obrigatório (D-011). Frágil: a health
  # check abaixo confirma; em caso de queda, rode `stack.sh down` + `up`.
  nohup "$KUBECTL" -n "$NS" port-forward svc/gateway 8088:8088 >"$LOG_FILE" 2>&1 &
  echo $! > "$PID_FILE"
  echo "port-forward iniciado (pid $(cat "$PID_FILE"), log: $LOG_FILE)"
}

wait_health() {
  local i code
  for i in $(seq 1 30); do
    code="$(curl -s -o /dev/null -w '%{http_code}' "${GATEWAY_URL}/actuator/health" 2>/dev/null || echo 000)"
    if [ "$code" = "200" ]; then
      echo "gateway health 200 (${GATEWAY_URL}/actuator/health)"
      return 0
    fi
    sleep 1
  done
  echo "gateway health não respondeu 200 em 30s (último code=${code}) — veja $LOG_FILE" >&2
  exit 1
}

up() {
  require_cluster
  check_deployments
  seed_admin
  start_port_forward
  wait_health
  if [ -n "$RUN_ID" ]; then
    "$HERE/cleanup.sh" "$RUN_ID" # baseline limpo antes da execução (D-014)
  fi
}

down() {
  if [ -n "$RUN_ID" ]; then
    "$HERE/cleanup.sh" "$RUN_ID" # teardown: remove os dados do run (D-014)
  fi
  if [ -f "$PID_FILE" ]; then
    local pid
    pid="$(cat "$PID_FILE")"
    if kill -0 "$pid" 2>/dev/null; then
      kill "$pid" 2>/dev/null || true
      echo "port-forward encerrado (pid $pid)"
    fi
    rm -f "$PID_FILE"
  else
    echo "nenhum port-forward registrado"
  fi
  # Restaura o estado determinístico do cluster (teardown limpo):
  # failure-rate de volta ao default 0.3 e payment re-escalado (replicas=1).
  "$HERE/failure-mode.sh" revert >/dev/null 2>&1 || true
  "$HERE/payment-down.sh" up >/dev/null 2>&1 || true
  echo "estado restaurado (failure-rate default, payment replicas=1)"
}

case "${1:-up}" in
  up) up ;;
  down) down ;;
  *) echo "uso: stack.sh up [runId] | down [runId]" >&2; exit 1 ;;
esac