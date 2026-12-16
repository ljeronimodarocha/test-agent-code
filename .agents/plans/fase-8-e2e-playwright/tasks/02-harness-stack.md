# Task 02 — Harness de stack (cluster kind)

**Plano:** `.agents/plans/fase-8-e2e-playwright/plano.md`
**Status:** pendente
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

- [ ] `stack.sh up` sobe/verifica o cluster, seed ADMIN (idempotente — `ON CONFLICT DO NOTHING`) e sobe o port-forward do gateway 8088.
- [ ] `http://localhost:8088/actuator/health` = 200 a partir da host.
- [ ] `failure-mode.sh set/revert` altera e reverte o `failure-rate` do payment (rollout confirmado).
- [ ] `payment-down.sh down/up` escala o payment 0↔1 e aguarda ready.
- [ ] `stack.sh down` encerra o port-forward (teardown limpo).

## Notas

- Cluster kind `estudo` já está de pé (control plane `127.0.0.1:44547`) com 15 deployments rodando (Fase 6). Gateway é **ClusterIP** → port-forward obrigatório.
- `.tools/` tem JDK 21, Maven 3.9.16, `bin/kind`, `bin/kubectl`, `env.sh` (gitignored).
- Admin seed: senha fixa + bcryptjs no setup (D-012). Não toca código da Fase 4.
- Port-forward é frágil (queda de conexão derruba o acesso) → health check antes dos specs + restart se necessário.
- Default `payment.gateway.failure-rate=0.3` → feliz precisa `0.0` para ser determinístico (D-011).