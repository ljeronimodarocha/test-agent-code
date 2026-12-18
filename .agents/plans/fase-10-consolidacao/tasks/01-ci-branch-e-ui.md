# Task 01 — CI: branch master + serviço ui

**Plano:** `.agents/plans/fase-10-consolidacao/plano.md`
**Status:** concluída
**Dependências:** —

## Objetivo

Corrigir o workflow de CI para que ele **dispare no branch default do repo (`master`)**
e passar a **incluir o serviço `ui`** na detecção/matrix/pipeline local.

## Passos

1. Em `.github/workflows/ci-per-service.yml`:
   - Trocar o gatilho `push: branches: [main]` → `branches: [master]`.
   - Trocar o gate do deploy `if: github.ref == 'refs/heads/main'` → `refs/heads/master`.
   - Adicionar o serviço `ui` ao `paths-filter` (filter `ui: - 'ui/**'`).
2. A matrix passa a incluir `ui` quando `ui/**` muda; o job roda `mvn -pl ui package`
   **não** se aplica a `ui` (é Node, não Maven). Ajustar o job para: se `service == ui`,
   usar `npm ci && npm run build` em vez de Maven, e o `docker build` usa `ui/Dockerfile`.
3. Em `ci/pipeline.sh` e `ci/affected-services.sh`: incluir `ui` nas listas de
   serviços e no mapeamento de caminhos afetados.
4. Validar: `bash -n` nos scripts; parse do YAML do workflow (`python3 -c yaml.safe_load`);
   rodar `ci/affected-services.sh` com um path `ui/` de exemplo e confirmar que `ui` aparece.

## Critérios de aceitação

- [x] Workflow-alvo e gate de deploy apontam para `master` (não `main`).
- [x] `ui` está em `paths-filter` da matriz e no job `build-test-deploy` (com build Node, não Maven).
- [x] `ci/pipeline.sh` e `ci/affected-services.sh` reconhecem `ui`.
- [x] YAML do workflow parseia e scripts passam `bash -n`.
- [x] Questão "E2E no CI" registrada nas Notas (não viável em runner sem kind; fora do escopo).

## Notas

**Evidências (validado):**
- `.github/workflows/ci-per-service.yml`: `push.branches=[master]` (l.12); gate de deploy
  `refs/heads/master` (l.111); filter `ui: 'ui/**'` (l.47-48); `setup-java` condicionado a
  `!= 'ui'` e `setup-node@v4` (node 20, cache npm) a `== 'ui'`; step "Build + test" com
  branch `ui` → `cd ui && npm ci && npm run build`, senão `mvn -B -pl <svc> package`.
- Deploy: sem o secret `KUBECONFIG`, o passo imprime skip e `exit 0` (não quebra o CI em
  master; kind local é inacessível do runner). Com o secret, roda `kubectl set image` +
  `rollout status`. Container `ui` confirmado em `k8s/ui.yaml` (l.19).
- `ci/pipeline.sh`: `SERVICES` += `ui`; build condicional (Node p/ ui); `mgmt_port ui=80` +
  `health_path ui="/"` (nginx serve `/`, não `/actuator/health`).
- `ci/affected-services.sh`: `SERVICES` += `ui`; `ui/**` → `ui`; fan-out de `pom.xml`
  exclui `ui` (alinhado ao CI, onde `ui` não dispara com pom.xml).
- Validação: `yaml.safe_load` OK; `bash -n` OK; mapeamentos conferidos —
  `ui/src/App.tsx`→`ui`; `pom.xml`→7 serviços Java (sem ui);
  `catalog/.../catalog.proto`→`cart catalog gateway order` (dono+consumidores, sem ui).

**Fix incidental (bug pré-existente, corrigido):** o fan-out de proto em
`affected-services.sh` usava `[[ -f … ]] && add "$s"`, que com `set -euo pipefail`
**abortava o script** quando o primeiro serviço da lista não tinha a cópia (ex.: `auth`
não tem `catalog.proto`). Trocado por `if [[ -f … ]]; then add; fi`. Bug não relacionado a
`ui`/branch, mas estava no arquivo editado e quebrava o mapeamento de proto — corrigido.

- O leg de deploy (`kubectl set image` com `secrets.KUBECONFIG` para kind local) continua
  limitado: um runner `ubuntu-latest` não alcança um kind local. Gate em `master`
  (coerência) + skip sem secret; deploy real é local (`ci/pipeline.sh`). Ver D-026.
- E2E no CI: requer cluster kind no runner — registrado como questão aberta, não implementado.

**Correção posterior (PR #2, run #5 do CI):** o passo "Publish image" falhava com
`error from registry: denied` em todos os serviços da matrix — o alvo
`ghcr.io/<owner>/estudo/<svc>` não é repo-scoped, e o `GITHUB_TOKEN` (mesmo com
`packages: write`) só publica em pacotes vinculados ao repositório. O passo nunca
havia sido exercitado antes porque as runs anteriores do CI não tinham serviços Java
detectados (a Fase 9 tocava só `ui/`, que o workflow antigo nem mapeava). Corrigido
para `ghcr.io/<owner>/<repo>/<svc>` (publish + referência do deploy + comentário em
`permissions`); D-026 atualizado. Além disso, o `docker push` ganhou retry limitado
(3 tentativas, backoff 10s) para absorver a negação transitória de criação em
paralelo documentada no D-024 (a última tentativa falha o job — falha real não é
mascarada). Build+test e build da imagem já passavam — a falha era só no push.