#!/usr/bin/env bash
# ci/affected-services.sh — mapeia caminhos alterados para os servicos afetados.
#
# Mono-repo (ADR-008): cada servico e um modulo top-level. Um cambio em
# <servico>/... so marca esse servico (gatilho isolado). Cambio em pom.xml raiz
# marca TODOS (config de build compartilhada). Cambio em um .proto marca o dono
# + todos os servicos que tem uma copia desse proto (protos sao duplicados por
# modulo — ver .agents/docs/discussoes.md).
#
# Uso:
#   ci/affected-services.sh                # mudancas na arvore de trabalho (vs HEAD)
#   ci/affected-services.sh --ref <ref>    # diff contra <ref> (ex.: HEAD~1)
#   ci/affected-services.sh <arq...>       # arquivos explicitos (para testar gatilhos)
#
# Saida: um nome de servico por linha (vazio se nenhum servico e afetado).
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
# monolith intencionalmente FORA (D-029 Resolvido, opcao (b)): e referencia
# didatica da "dor" (D-008) / fachada de transicao, sem Dockerfile e nao
# implantado (fora do pipeline/deploy). Mudancas em monolith/** nao disparam job
# de CI — registrado em .agents/docs/discussoes.md.
SERVICES=(auth catalog cart order payment notification gateway ui)

is_service() {
  local x="$1" s
  for s in "${SERVICES[@]}"; do [[ "$x" == "$s" ]] && return 0; done
  return 1
}

# Coleta os arquivos alterados conforme o modo.
collect_files() {
  if [[ $# -gt 0 ]]; then
    printf '%s\n' "$@"
    return
  fi
  # Default: mudancas staged+unstaged (vs HEAD) + untracked (exceto ignorados).
  {
    git -C "$ROOT" diff --name-only HEAD 2>/dev/null || true
    git -C "$ROOT" ls-files --others --exclude-standard 2>/dev/null || true
  } | sort -u
}

affected=()
add() { affected+=("$1"); }

# --ref <ref>: diff contra um ref git.
REF=""
if [[ "${1:-}" == "--ref" ]]; then
  REF="${2:?--ref exige um nome de ref}"
  shift 2
fi

map_file() {
  local f="$1"
  [[ -z "$f" ]] && return
  local top="${f%%/*}"

  # Proto (duplicado por modulo): dono + consumidores (toda copia do mesmo nome).
  # Usa `if` (nao `[[ ]] && add`) para nao abortar com `set -e` quando um servico
  # nao tem a copia (o `&&` curto-circuitava e derrubava o script).
  if [[ "$f" == */src/main/proto/*.proto ]]; then
    local proto s
    proto="$(basename "$f")"
    for s in "${SERVICES[@]}"; do
      if [[ -f "$ROOT/$s/src/main/proto/$proto" ]]; then add "$s"; fi
    done
    return
  fi

  # Modulo top-level = servico.
  if is_service "$top"; then
    add "$top"
    return
  fi

  # pom.xml raiz = config compartilhada -> todos os servicos de negocio.
  # ui nao usa Maven (Node), entao nao e disparado por pom.xml (alinhado ao
  # paths-filter do CI, onde `ui` so dispara com `ui/**`).
  if [[ "$f" == "pom.xml" ]]; then
    for s in "${SERVICES[@]}"; do [[ "$s" == "ui" ]] || add "$s"; done
    return
  fi

  # Demais (ci/, .github/, .agents/, docs) -> nenhum servico de negocio.
}

if [[ -n "$REF" ]]; then
  while IFS= read -r f; do map_file "$f"; done < <(git -C "$ROOT" diff --name-only "$REF" 2>/dev/null || true)
else
  while IFS= read -r f; do map_file "$f"; done < <(collect_files "$@")
fi

# Dedup + ordena (sem linha vazia quando nada foi afetado).
if [[ ${#affected[@]} -gt 0 ]]; then
  printf '%s\n' "${affected[@]}" | sort -u
fi