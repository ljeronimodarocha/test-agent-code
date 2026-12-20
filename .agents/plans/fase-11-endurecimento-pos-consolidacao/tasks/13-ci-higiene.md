# Task 13 — Higiene de CI (D-029, D-030)

**Plano:** `.agents/plans/fase-11-endurecimento-pos-consolidacao/plano.md`
**Status:** pendente
**Dependências:** —

## Objetivo

Fechar as lacunas de automação: CI sem lint, secret scan, relatório de teste, coverage,
timeout e concurrency; UI sem ESLint nem vitest; suíte E2E não roda em CI; monólito fora
da detecção de serviços afetados; manifestos k8s não validados.

## Passos

1. `.github/workflows/ci-per-service.yml` (150 linhas): adicionar `timeout-minutes` por
   job; `concurrency: ci-${{ github.ref }}` + `cancel-in-progress: true` para PRs;
   `actions/upload-artifact` do relatório surefire (falhas de teste aparecem só em log hoje).
2. **ESLint na UI**: `eslint.config.js` (typescript-eslint) + step de lint no CI
   (hoje a única rede de segurança é `tsc` — `ui/tsconfig.json:14-17` estrito, bom).
3. **vitest na UI**: `ui/package.json:7-11` só tem dev/build/preview — adicionar vitest +
   @testing-library; teste unitário do single-flight de refresh (`client.ts:64-91`) e do
   `AuthContext` (integra com task 07).
4. **Secret scan**: gitleaks (repo com KUBECONFIG/senhas em YAMLs — `k8s/01-secret.yaml`,
   compose, application.properties).
5. **Monólito** (`ci/affected-services.sh:19` — `SERVICES` sem monolith): decidir (D-029)
   — adicionar à matrix (escopo ativo) ou tratar como arquivado/referência (registrar).
6. **Manifestos k8s**: mudanças em `k8s/**` hoje não disparam nenhum job — adicionar
   validação (kubeconform) quando `k8s/` muda.
7. **E2E no CI** (D-030): decidir — job noturno com kind no runner (pesado) ou manter
   local-only + documentar por quê não (já registrado nas notas da task 01 fase-10).
8. JaCoCo com gate mínimo (opcional — `pom.xml` raiz não tem; registrar se não implementar).

## Critérios de aceitação

- [ ] Timeouts/concurrency/artifact no workflow; lint + secret scan no CI.
- [ ] ESLint + vitest na UI (teste do single-flight de refresh).
- [ ] Monólito resolvido (matrix ou registrado); kubeconform em `k8s/**`.
- [ ] E2E no CI decidido (implementado ou registrado).
- [ ] YAML parseia; scripts `bash -n` OK.

## Notas

- Publish GHCR com retry/backoff já bem feito (`:118-130`); permissões corretas
  (`:72-74`); `check-protos` em todo push (`:55-60`) — pontos fortes, não mexer.
- `packages: write` global pode ser escopado por job que publica (higiene menor).
- `.gitignore`: faltam `*.tsbuildinfo`, cobertura (se vitest entrar), kubeconfig local.
