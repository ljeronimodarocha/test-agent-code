# Task 02 — Harness de stack (cluster kind)

**Plano:** `.agents/plans/fase-8-e2e-playwright/plano.md`
**Status:** concluída
**Dependências:** 01

## Objetivo

Script que prepara/acessa a stack de teste no cluster kind `estudo`: checa o cluster, seed do usuário ADMIN, port-forward do gateway 8088 e teardown; mais os controles de `failure-rate` e payment down/up.

## Passos

1. `e2e/harness/stack.sh up`:
   - Checa `kind get clusters | grep estudo` e `kubectl cluster-info`; falha com orientação se ausente.
   - Checa deployments `estudo` Available (gateway + 6 serviços + bancos + rabbitmq/redis).
   - **Seed ADMIN** via `kubectl -n estudo exec deploy/postgres-auth -- psql -U estudo -d auth_db -c "INSERT INTO users (email, password_hash, role) VALUES ('e2e-admin@estudo.com', '<bcrypt>', 'ADMIN') ON CONFLICT (email) DO NOTHING;"` (hash gerado no setup com bcryptjs, senha fixa).
   - `kubectl -n estudo port-forward svc/gateway 8088:8088` (background, PID gravado); aguarda `http://localhost:8088/actuator/health` = 200.
2. `e2e/harness/stack.sh down`: mata o port-forward (PID), restaura estado.
3. `e2e/harness/failure-mode.sh set 0.0|1.0`: `kubectl -n estudo set env deployment/payment PAYMENT_GATEWAY_FAILURE_RATE=<v>` + `kubectl -n estudo rollout status deployment/payment --timeout=120s`. `revert`: `kubectl -n estudo set env deployment/payment PAYMENT_GATEWAY_FAILURE_RATE-` (volta ao default 0.3).
4. `e2e/harness/payment-down.sh down|up`: `kubectl -n estudo scale deployment/payment --replicas=0|1` + aguarda ready (probe `/actuator/health` na 8094).
5. Validar que a host alcança o gateway (health 200) e que os helpers do Task 01 funcionam contra ele.

## Critérios de aceitação

- [x] `stack.sh up` sobe/verifica o cluster, seed ADMIN (idempotente — `ON CONFLICT DO NOTHING`) e sobe o port-forward do gateway 8088.
- [x] `http://localhost:8088/actuator/health` = 200 a partir da host.
- [x] `failure-mode.sh set/revert` altera e reverte o `failure-rate` do payment (rollout confirmado).
- [x] `payment-down.sh down/up` escala o payment 0↔1 e aguarda ready.
- [x] `stack.sh down` encerra o port-forward (teardown limpo).

## Notas

- Cluster kind `estudo` já está de pé (control plane `127.0.0.1:44547`) com 15 deployments rodando (Fase 6). Gateway é **ClusterIP** → port-forward obrigatório.
- `.tools/` tem JDK 21, Maven 3.9.16, `bin/kind`, `bin/kubectl`, `env.sh` (gitignored).
- Admin seed: senha fixa + bcryptjs no setup (D-012). Não toca código da Fase 4.
- Port-forward é frágil (queda de conexão derruba o acesso) → health check antes dos specs + restart se necessário.
- Default `payment.gateway.failure-rate=0.3` → feliz precisa `0.0` para ser determinístico (D-011).
- **Evidências (2026-12-16):**
- Scripts criados e executáveis: `e2e/harness/stack.sh` (up/down), `failure-mode.sh` (set/revert), `payment-down.sh` (down/up). `stack.sh up`: cluster kind `estudo` OK, 15 deployments disponíveis, seed ADMIN (bcryptjs + `ON CONFLICT DO NOTHING`, role=ADMIN verificado no banco), port-forward (PID em `.port-forward.pid`), health 200.
- Helpers do Task 01 validados contra a stack (spec temporária, removida após): register/login (`createUser`), `userIdByEmail`, `createProduct` (ADMIN), `stockForProduct`, GET /cart com Bearer → **1 passed (1.2s)**.
- `failure-mode.sh set 1.0`: rollout confirmado + `PAYMENT_GATEWAY_FAILURE_RATE=1.0` presente no pod; fluxo de falha validado (spec temporária): **3 checkouts → 500**, 3 pedidos `CANCELLED`, carrinho preservado → **1 passed (2.9s)**. Evidência forte do binding (com default 0.3, 3 falhas seguidas teriam prob. 2,7%). Spring `SystemEnvironmentPropertySource` resolve `payment.gateway.failure-rate` via dots/hífens→underscore + uppercase (fonte confirmada).
- `failure-mode.sh revert`: rollout confirmado, env ausente no pod → default 0.3 ativo.
- `payment-down.sh down`: replicas=0, readyReplicas vazio; `up`: replicas=1, rollout ready (probe /actuator/health 8094).
- `stack.sh down`: port-forward encerrado (health 000 após) + estado restaurado (failure-rate default, payment replicas=1); `stack.sh up` re-executado → stack saudável (deixada UP para as tasks 03+).
- `helpers/db.ts` endurecido: resolução de kubectl via `KUBECTL_BIN` → PATH → `.tools/bin/kubectl` (corrige `spawnSync kubectl ENOENT` quando o Playwright roda sem PATH das ferramentas).
- `.gitignore`: `e2e/harness/.port-forward.pid` e `.port-forward.log`.
- Atenção operacional (registrada nos scripts): o banco do payment usa emptyDir (efêmero) — `set env`/scale recriam o schema via Flyway e perdem o histórico de payments; os testes criam os pedidos APÓS cada mudança de estado, logo é consistente.