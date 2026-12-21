# Task 13 — Higiene de CI (D-029, D-030)

**Plano:** `.agents/plans/fase-11-endurecimento-pos-consolidacao/plano.md`
**Status:** concluída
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

- [x] Timeouts/concurrency/artifact no workflow; lint + secret scan no CI.
- [x] ESLint + vitest na UI (teste do single-flight de refresh).
- [x] Monólito resolvido (matrix ou registrado); kubeconform em `k8s/**`.
- [x] E2E no CI decidido (implementado ou registrado).
- [x] YAML parseia; scripts `bash -n` OK.

## Notas

- Publish GHCR com retry/backoff já bem feito (`:118-130`); permissões corretas
  (`:72-74`); `check-protos` em todo push (`:55-60`) — pontos fortes, não mexer.
- `packages: write` global pode ser escopado por job que publica (higiene menor).
- `.gitignore`: faltam `*.tsbuildinfo`, cobertura (se vitest entrar), kubeconfig local.

### Evidências (2026-12-21)

**Workflow `ci-per-service.yml` (critério 1):**
- `concurrency` no topo: `group: ci-${{ github.ref }}` + `cancel-in-progress: ${{
  github.event_name == 'pull_request' }}` (cancela runs obsoletos do mesmo ref em PRs;
  push em master não cancela).
- `timeout-minutes` por job: detect/check-protos/detect-k8s=5, secret-scan/validate-k8s=10,
  build-test-deploy=20.
- `permissions` de mínimo privilegio: topo `contents: read`; `packages: write` escopado só
  no `build-test-deploy` (job que publica no GHCR) — resolve a nota de higiene menor.
- `actions/upload-artifact@v4` do `target/surefire-reports/` por serviço Java
  (`name: surefire-<svc>`, `retention-days: 7`, `if-no-files-found: warn`) — falhas de
  teste deixam de aparecer só no log.
- Job `secret-scan`: `gitleaks/gitleaks-action@v2` com `fetch-depth: 0` (varre o histórico;
  segredo pode estar em qualquer arquivo, sem filtro de paths). **Verificado localmente:**
  gitleaks v8.30.1 no histórico git → **0 leaks** (os 2 achados do scan da working-tree são
  em `.tools/`, gitignored → não existem no checkout do CI). Repo limpo com as regras
  default; sem `.gitleaks.toml` necessário.
- Jobs `detect-k8s` + `validate-k8s`: `detect-k8s` filtra `k8s/**` (output `changes`);
  `validate-k8s` (`if: contains(fromJSON(...), 'k8s')`) baixa o binário do kubeconform
  (release v0.8.0, asset `kubeconform-linux-amd64.tar.gz`) e roda
  `kubeconform -summary -ignore-missing-schemas k8s/`. **Verificado localmente:** kubeconform
  v0.8.0 → 43 resources / 12 files, Valid: 43, Invalid: 0.
- Step do `ui` no matrix agora roda `npm ci && npm run lint && npm run test && npm run build`
  (lint + teste unitário + build).

**ESLint na UI (critério 2):**
- `ui/eslint.config.js` (flat config do eslint 9): `eslint.configs.recommended` +
  `tseslint.configs.recommended` (typescript-eslint v8; não type-checked — barato/estável),
  ignores `dist/**` + `node_modules/**`.
- DevDeps adicionados: `eslint ^9.39.5`, `@eslint/js ^9.39.5`, `typescript-eslint ^8.77.0`
  (peer de typescript-eslint 8 suporta eslint ^9). Script `"lint": "eslint ."`.
- Corrigido o único achado: directive `eslint-disable-next-line no-console` **vestigial** em
  `ErrorBoundary.tsx` (no-console não está no set recommended) → removido. `npm run lint` →
  **exit 0, 0 problems**.

**vitest na UI (critério 2):**
- vitest já existia (task 07): `client.test.ts` (single-flight de refresh + queda de
  sessão) — 2 testes verdes.
- **Adicionado** `ui/src/auth/AuthContext.test.tsx` (integra com task 07): 2 testes —
  (1) restauração da sessão do token armazenado (lazy init → user/isAdmin correctos via JWT);
  (2) queda da sessão quando o refresh falha (`subscribeUnauthorized` → `setUser(null)`).
  Usa `@testing-library/react ^16.3.3` + `jsdom ^25.0.1` (ambiente jsdom por docblock;
  jsdom 25 por engine Node ≥18 — o CI usa Node 20; jsdom 31 exigiria Node ≥22). Provider e
  consumer importados dinamicamente no MESMO teste (mesma instância de contexto após
  `resetModules`). `localStorage` não é exposto no vitest+jsdom → limpeza guardada por
  `typeof` (tokens ficam em memória via `setTokens`, que atribui antes do try/catch do
  client.ts).
- `npm run test` → **4 testes verdes** (client 2 + AuthContext 2). `npm run build`
  (tsc estrito + vite) → OK. `npm ci` (o que o CI roda) → limpo (lockfileVersion 3 com os
  novos deps).

**Monólito — D-029 Resolvido (critério 3):** opção **(b) arquivado/referência**. Registrado
em `.agents/docs/discussoes.md` (D-029 **Resolvido**) + comentário em
`ci/affected-services.sh` (monolith intencionalmente fora: referência didática D-008 /
fachada de transição, sem Dockerfile, não implantado). Não entra na matrix/pipeline.

**kubeconform em `k8s/**` (critério 3):** job `validate-k8s` disparado por mudanças em
`k8s/**` (verificado: 43 resources válidos).

**E2E no CI — D-030 Resolvido (critério 4):** opção **(b) local-only + documentado**.
Registrado em `.agents/docs/discussoes.md` (D-030 **Resolvido**): harness exige cluster
kind (inacessível do runner); kind no runner seria pesado. A suíte (8 specs) roda local
via `e2e/harness/stack.sh` + `npx playwright test` antes do MR. O CI cobre build+teste
unitário por serviço.

**JaCoCo (passo 8, opcional):** **não implementado** (registrado aqui). O `pom.xml` raiz não
tem JaCoCo; adicionar um gate de coverage a todos os módulos é mudança maior sem ganho
proporcional para o estudo (os testes unitários já rodam no `package`). Fica como possível
extensão futura.

**Verificação final (critério 5):**
- `.github/workflows/ci-per-service.yml` parseia (python `yaml.safe_load`): 6 jobs
  (detect, check-protos, secret-scan, detect-k8s, validate-k8s, build-test-deploy),
  concurrency/permissions corretos.
- `bash -n` OK em todos os scripts: `ci/affected-services.sh`, `ci/check-protos.sh`,
  `ci/pipeline.sh`, `e2e/harness/{cleanup,failure-mode,payment-down,stack}.sh`.
- UI: `npm ci` limpo + `npm run lint` (0 problems) + `npm run test` (4 verdes) +
  `npm run build` OK.

**`.gitignore`:** adicionados `*.tsbuildinfo`, `ui/coverage/`, `kubeconfig.yaml` (a nota da
task pediu exatamente estes).