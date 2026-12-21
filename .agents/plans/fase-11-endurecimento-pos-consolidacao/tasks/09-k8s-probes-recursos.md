# Task 09 — k8s: probes, recursos e segurança

**Plano:** `.agents/plans/fase-11-endurecimento-pos-consolidacao/plano.md`
**Status:** concluída
**Dependências:** —

## Objetivo

Endurecer os manifests k8s: liveness usa o mesmo `/actuator/health` agregado do
readiness (DB/RabbitMQ) → restart loop quando o Postgres oscila; sem startupProbe; sem
CPU limits; sem securityContext; infra sem liveness.

## Passos

1. Separar liveness/readiness nos 7 apps Java (`k8s/auth.yaml:41-44`, `gateway.yaml:45-48`,
   `catalog.yaml:42-45`, `cart.yaml:41-44`, `order.yaml:48-51`, `payment.yaml:40-43`,
   `notification.yaml:45-48`): liveness → group `liveness` (Spring Boot 3 separa
   liveness/readiness via `management.endpoint.health.probes.enabled=true`), readiness →
   group `readiness`; adicionar `startupProbe` (Spring expõe probes).
2. `requests.cpu` + limits de CPU nos serviços Java (hoje só memória: 512Mi apps,
   256Mi infra, 128Mi ui) — QoS Burstable sem CPU é cego para eviction/scheduling.
3. `securityContext` (runAsNonRoot) nos pods; `imagePullPolicy` explícito nos manifests.
4. Infra (`k8s/10-infra.yaml`): liveness no rabbitmq (`:35-38`), redis (`:79-82`),
   postgres×6 (`:126-129` etc.) — hoje só readinessProbe.
5. Decidir (D-031): NetworkPolicy (isolar namespace `estudo`) + PDB — implementar ou
   registrar como conscious gap. HPA também (replicas=1 em tudo hoje).
6. Validar: `kubectl apply --dry-run` ou kubeconform nos manifests alterados; cluster de
   pe se disponível (oscilar postgres → apps saudáveis não reiniciam).

## Critérios de aceitação
- [x] Liveness ≠ readiness (group separado) + startupProbe nos 7 apps.
- [x] CPU requests/limits definidos nos serviços Java.
- [x] securityContext + imagePullPolicy nos manifests.
- [x] Infra com liveness; NetworkPolicy/PDB decididos (implementados ou registrados).
- [x] Manifestos validam (dry-run/kubeconform).

## Notas

- D-016 já fechou memoria (apps 512Mi, infra 256Mi) — não reabrir; esta task só adiciona
  CPU + probes + securityContext.
- `emptyDir` na infra (efêmero) é documentado (D-010) — não muda aqui.
- Related: D-026 (registry) — task 14; `imagePullPolicy` interage com a armadilha do
  `:local` (cache no node do kind, sem re-pull).

### Evidências (Fase 11 / task 09)

**Health groups (7 apps Java):** config explícita em `application.properties` de auth,
catalog, cart, order, payment, notification e gateway:
- `management.endpoint.health.group.liveness.include=livenessState` (processo puro — sem
  DB/RabbitMQ → não reinicia quando o Postgres oscila).
- `management.endpoint.health.group.readiness.include=readinessState,db` (+ `rabbit` para
  order e notification, que dependem do RabbitMQ; gateway é process-only).

**Correção do contributor de saúde do RabbitMQ:** o id real do contributor é `rabbit`, não
`rabbitmq` (confirmado empiricamente via show-details: componentes
`['db','diskSpace','livenessState','ping','rabbit','readinessState']` e via source do
Spring Boot `RabbitHealthContributorAutoConfiguration` — `@ConditionalOnEnabledHealthIndicator("rabbit")`).
Order e notification estavam com `rabbitmq` no group → crash-loop
(`NoSuchHealthContributorException: Included health contributor 'rabbitmq' ... does not exist`).
Corrigido para `rabbit` nos properties de order e notification; rebuild+deploy resolveram.

**Verificação empírica (cluster `estudo`):**
- PANORAMA pós-fix: os 7 apps Java ready=1/1; liveness=200 e readiness=200 em todos;
  agg health `groups=['liveness','readiness']`, status UP em todos os 7.
- Deployment vivo do order: resources cpu 250m/1000m + mem 512Mi; securityContext
  runAsNonRoot/runAsUser 1000/allowPrivilegeEscalation:false/drop ALL; imagePullPolicy
  Always; probes startup/readiness/liveness apontando para os grupos corretos.
- Teste de outage do postgres-auth (já executado): durante a queda, liveness seguiu 200/UP
  e readiness 503/DOWN com restartCount 0 — o comportamento intended (liveness desacoplado
  do DB).
- UI non-root: nginx UID 101, listen 8080 (porta não-privilegiada), Service mantém port 80
  → targetPort http (port-forward `18080:80` inalterado); HTTP 200 verificado.

**CPU/securityContext/imagePullPolicy/startupProbe:** presentes nos 7 manifests de apps
(CPU 250m/1000m) e no `ui.yaml` (CPU 50m/250m, runAsNonRoot, imagePullPolicy Always).
Infra (`10-infra.yaml`): 8 containers com livenessProbe (rabbitmq, redis, postgres×6).

**D-031 Resolvido** (ver `.agents/docs/discussoes.md`): (a) implementado CPU +
securityContext; (b) conscious gaps — NetworkPolicy (CNI `kindnet` não enforce), PDB
(replicas:1 moot), HPA (sem metrics-server; escala do catalog verificada via load test
da Fase 5).

**Validação:** `kubectl apply --dry-run=client -f k8s/` — todos os manifests válidos.
