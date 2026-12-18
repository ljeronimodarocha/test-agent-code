#!/usr/bin/env bash
# ci/pipeline.sh <servico> [tag] — pipeline de CI/CD POR SERVICO.
#
# Etapas: build + teste -> imagem docker -> publica no registry local ->
# deploy isolado no Kubernetes (kubectl set image no deployment do servico).
# So toca o deployment do servico pedido (os demais ficam untouched).
#
# Requires: JDK/Maven em .tools/, docker, cluster kind "estudo" no ar, e um
# registry local "estudo-registry" na rede "kind" (porta 5000). O script sobe o
# registry se ele nao estiver de pé.
#
# Uso:
#   ci/pipeline.sh auth            # build/testa/deploya o auth com tag "local"
#   ci/pipeline.sh catalog v2      # tag "v2"
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT"
# shellcheck disable=SC1091
[[ -f .tools/env.sh ]] && source .tools/env.sh
export PATH="$ROOT/.tools/bin:$PATH"

SERVICES=(auth catalog cart order payment notification gateway ui)
mgmt_port() {
  case "$1" in
    auth) echo 8090 ;;
    catalog) echo 8091 ;;
    cart) echo 8092 ;;
    order) echo 8093 ;;
    payment) echo 8094 ;;
    notification) echo 8095 ;;
    gateway) echo 8088 ;;
    ui) echo 80 ;;
    *) echo "" ;;
  esac
}
health_path() {
  case "$1" in
    ui) echo "/" ;;
    *) echo "/actuator/health" ;;
  esac
}

svc="${1:?uso: ci/pipeline.sh <servico> [tag]}"
tag="${2:-local}"
REGISTRY="estudo-registry:5000"          # endereco visto pelo node do kind
PUSH_ADDR="localhost:5000"               # endereco visto pelo host (porta mapeada)
IMAGE="estudo/${svc}:local"
REG_IMAGE="${REGISTRY}/estudo/${svc}:${tag}"

echo "[pipeline] servico=${svc} tag=${tag}"

# Garante o registry local de pé (rede kind, porta 5000).
if ! curl -sf "http://localhost:5000/v2/_catalog" >/dev/null 2>&1; then
  echo "[pipeline] subindo registry local (estudo-registry)..."
  docker run -d --name estudo-registry --network kind -p 5000:5000 registry:2 >/dev/null
  sleep 2
fi

echo "[1/5] build + teste ${svc}"
# Java: `package` (nao `test`) roda os testes E gera o jar — o Dockerfile faz
# COPY target/*.jar; sem o jar o build da imagem falha (jar velho/ausente).
# ui: Node (npm ci + build); nao e modulo Maven.
if [[ "${svc}" == "ui" ]]; then
  (cd ui && npm ci && npm run build)
else
  mvn -q -pl "${svc}" package
fi

echo "[2/5] imagem docker (${IMAGE})"
docker build -q -t "${IMAGE}" "${svc}/"

echo "[3/5] publica no registry (${PUSH_ADDR}/estudo/${svc}:${tag})"
docker tag "${IMAGE}" "${PUSH_ADDR}/estudo/${svc}:${tag}"
docker push -q "${PUSH_ADDR}/estudo/${svc}:${tag}"

echo "[4/5] deploy isolado (kubectl set image deployment/${svc})"
kubectl -n estudo set image "deployment/${svc}" "${svc}=${REG_IMAGE}"
kubectl -n estudo rollout status "deployment/${svc}" --timeout=120s

echo "[5/5] health do ${svc}"
port="$(mgmt_port "${svc}")"
hpath="$(health_path "${svc}")"
pod="$(kubectl -n estudo get pods -l "app=${svc}" -o jsonpath='{.items[0].metadata.name}')"
if [[ -n "$pod" && -n "$port" ]]; then
  code="$(kubectl -n estudo exec "$pod" -- sh -c "curl -s -o /dev/null -w '%{http_code}' http://localhost:${port}${hpath}" 2>/dev/null || echo 000)"
  echo "[pipeline] health ${svc}: HTTP ${code}"
fi

echo "[pipeline] concluido: ${svc} -> ${REG_IMAGE}"