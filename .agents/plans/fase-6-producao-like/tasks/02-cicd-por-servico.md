# Task 02 — CI/CD por serviço

**Plano:** `.agents/plans/fase-6-producao-like/plano.md`
**Status:** concluída
**Dependências:** 01

## Objetivo

Pipeline de CI/CD que builda/testa/deploya cada serviço de forma independente.

## Passos

1. Definir um pipeline por serviço (build → teste → imagem → deploy).
2. Separar gatilhos por caminho/módulo (mudança em `auth/` só redeploya auth).
3. Publicar imagens por serviço (registry).
4. Integrar deploy ao Kubernetes (ex.: Manifests/Helm update).
5. Validar que alterar um serviço não dispara deploy dos outros.

## Critérios de aceitação

- [x] Pipeline roda build + teste por serviço.
- [x] Deploy isolado (mudança em um serviço não redeploya os outros).
- [x] Imagens publicadas por serviço.

## Notas

- **Registry local:** container `estudo-registry` (`registry:2`) na rede `kind`, porta 5000. O containerd do node foi configurado (`/etc/containerd/certs.d/estudo-registry:5000/hosts.toml` + `config_path` no `config.toml`) para tratá-lo como insecure (HTTP) — o node passa a **puxar** imagens do registry.
- **`ci/affected-services.sh`** — mapeia caminhos alterados → serviços: módulo top-level = serviço; `pom.xml` raiz = todos; `.proto` = dono + todos os serviços que têm cópia desse proto (protos são duplicados por módulo — sem pasta compartilhada). `ci/`, `.agents/` = nenhum serviço.
- **`ci/pipeline.sh <svc> [tag]`** — pipeline por serviço: (1) `mvn -pl <svc> test`, (2) `docker build`, (3) push ao registry (`localhost:5000/estudo/<svc>:<tag>`), (4) deploy isolado (`kubectl -n estudo set image` + `rollout status`), (5) health no actuator. Sobe o registry se necessário.
- **`.github/workflows/ci-per-service.yml`** — definição do pipeline (dorny/paths-filter por serviço + matrix build/test/image/push/deploy). Não há remote git → é a *definição*; a validação é local via `ci/`.
- **Validação de gatilhos:** `auth/*.java`→`auth`; `pom.xml`→todos os 7; `catalog/src/main/proto/catalog.proto`→`catalog`+`cart`+`order`+`gateway` (dono+consumidores); `cart/*.java`→`cart`; `ci/`/`.agents/`→vazio.
- **Validação de deploy isolado:** `ci/pipeline.sh auth` e `ci/pipeline.sh catalog` rodaram build+teste+imagem+push+deploy; **só** os deployments de auth/catalog mudaram (imagem → `estudo-registry:5000/...`), os demais `untouched`; registry passou a expor `estudo/auth` + `estudo/catalog` (tag `local`); health 200 nos dois.
- **Coerência:** os manifests em `k8s/` permanecem com `estudo/<svc>:local` (baseline via `kind load`, Task 01); o CI/CD faz deploy **imperativo** via `set image` para a ref do registry. `kubectl apply -f k8s/<svc>.yaml` reverte ao baseline.