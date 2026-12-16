#!/usr/bin/env bash
# Escala o payment-service 0 <-> 1 (Fase 8 / Task 02): cenário UNAVAILABLE da
# saga (order-service -> payment via gRPC; GrpcRetry 200->400ms, 3 tentativas
# esgotam -> CANCELLED). down = replicas 0; up = replicas 1 + ready.
#
# Atenção: o banco do payment usa emptyDir (efêmero, D-010) — escalar para 0 e
# voltar recria o schema via Flyway (histórico de payments perdido entre fases;
# os testes criam os pedidos APÓS cada mudança, então é consistente).
#
# Uso:
#   harness/payment-down.sh down   # replicas=0 + aguarda readyReplicas=0
#   harness/payment-down.sh up     # replicas=1 + rollout status (probe /actuator/health 8094)
set -euo pipefail

HERE="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO_ROOT="$(cd "$HERE/../.." && pwd)"
export PATH="$REPO_ROOT/.tools/bin:$PATH"

NS="${E2E_K8S_NAMESPACE:-estudo}"
KUBECTL="${KUBECTL_BIN:-kubectl}"

cmd="${1:-}"

wait_ready_replicas() {
  local want="$1" i avail
  for i in $(seq 1 60); do
    avail="$("$KUBECTL" -n "$NS" get deployment payment -o jsonpath='{.status.readyReplicas}' 2>/dev/null || true)"
    if [ "${avail:-0}" = "$want" ]; then
      return 0
    fi
    sleep 2
  done
  echo "payment não atingiu readyReplicas=${want} em 120s (atual=${avail:-0})" >&2
  exit 1
}

# Aguarda a terminação COMPLETA do pod (nenhum pod "payment-*"), não só
# readyReplicas=0. Evita a corrida do drain/terminationGracePeriod: durante a
# terminação o pod ainda pode servir, e um Charge logo após o scale-to-0
# atingiria um pod terminando (retornando APPROVED em vez de UNAVAILABLE).
# Métrica: contagem de pods "payment-*" (status.replicas vem ausente/null a 0).
wait_terminated() {
  local i count
  for i in $(seq 1 60); do
    count="$("$KUBECTL" -n "$NS" get pods --no-headers 2>/dev/null | awk '{print $1}' | grep -c '^payment-' || true)"
    if [ "${count:-1}" = "0" ]; then
      return 0
    fi
    sleep 2
  done
  echo "payment não terminou (pods payment=${count:-?}) em 120s" >&2
  exit 1
}

case "$cmd" in
  down)
    "$KUBECTL" -n "$NS" scale deployment/payment --replicas=0
    wait_ready_replicas 0
    wait_terminated
    echo "payment down (replicas=0, sem endpoints -> gRPC UNAVAILABLE)"
    ;;
  up)
    "$KUBECTL" -n "$NS" scale deployment/payment --replicas=1
    "$KUBECTL" -n "$NS" rollout status deployment/payment --timeout=120s
    wait_ready_replicas 1
    echo "payment up (replicas=1, ready)"
    ;;
  *)
    echo "uso: payment-down.sh down|up" >&2
    exit 1
    ;;
esac