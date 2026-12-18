# Task 01 — CI: branch master + serviço ui

**Plano:** `.agents/plans/fase-10-consolidacao/plano.md`
**Status:** pendente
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

- [ ] Workflow-alvo e gate de deploy apontam para `master` (não `main`).
- [ ] `ui` está em `paths-filter` da matriz e no job `build-test-deploy` (com build Node, não Maven).
- [ ] `ci/pipeline.sh` e `ci/affected-services.sh` reconhecem `ui`.
- [ ] YAML do workflow parseia e scripts passam `bash -n`.
- [ ] Questão "E2E no CI" registrada nas Notas (não viável em runner sem kind; fora do escopo).

## Notas

- O leg de deploy (`kubectl set image` com `secrets.KUBECONFIG` para kind local) continua
  sendo limitado: um runner `ubuntu-latest` não alcança um kind local. Manter o gate em
  `master` (coerência), mas documentar que o deploy real é local (`ci/pipeline.sh`).
- E2E no CI: requer cluster kind no runner — registrado como questão aberta, não implementado.