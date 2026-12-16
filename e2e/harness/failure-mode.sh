#!/usr/bin/env bash
# Controla o failure-rate do gateway de pagamento simulado do payment-service
# (Fase 8 / Task 02, D-011 determinismo): 0.0 = happy path determinístico
# (o default 0.3 deixaria o checkout flakey); 1.0 = falha determinística
# (saga falha -> CANCELLED). `revert` volta ao default 0.3 do
# application.properties (payment.gateway.failure-rate).
#
# Env var: PAYMENT_GATEWAY_FAILURE_RATE — relaxed binding do Spring resolve
# payment.gateway.failure-rate (dots/hífens -> underscore, uppercase).
# O `set env` dispara rollout do deployment/payment (rollout status confirmado).
#
# Uso:
#   harness/failure-mode.sh set 0.0|1.0
#   harness/failure-mode.sh revert
set -euo pipefail

HERE="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO_ROOT="$(cd "$HERE/../.." && pwd)"
export PATH="$REPO_ROOT/.tools/bin:$PATH"

NS="${E2E_K8S_NAMESPACE:-estudo}"
KUBECTL="${KUBECTL_BIN:-kubectl}"
ENV_VAR="PAYMENT_GATEWAY_FAILURE_RATE"

cmd="${1:-}"
value="${2:-}"

case "$cmd" in
  set)
    if ! [[ "$value" =~ ^[0-9]+(\.[0-9]+)?$ ]]; then
      echo "valor inválido: '$value' (use 0.0 ou 1.0)" >&2
      exit 1
    fi
    "$KUBECTL" -n "$NS" set env "deployment/payment" "${ENV_VAR}=${value}"
    "$KUBECTL" -n "$NS" rollout status deployment/payment --timeout=120s
    echo "failure-rate=${value} aplicado (rollout confirmado)"
    ;;
  revert)
    "$KUBECTL" -n "$NS" set env "deployment/payment" "${ENV_VAR}-"
    "$KUBECTL" -n "$NS" rollout status deployment/payment --timeout=120s
    echo "failure-rate revertido ao default (0.3)"
    ;;
  *)
    echo "uso: failure-mode.sh set 0.0|1.0 | revert" >&2
    exit 1
    ;;
esac