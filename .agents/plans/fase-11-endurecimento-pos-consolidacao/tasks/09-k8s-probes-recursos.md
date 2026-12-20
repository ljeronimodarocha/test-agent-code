# Task 09 — k8s: probes, recursos e segurança

**Plano:** `.agents/plans/fase-11-endurecimento-pos-consolidacao/plano.md`
**Status:** pendente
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

- [ ] Liveness ≠ readiness (group separado) + startupProbe nos 7 apps.
- [ ] CPU requests/limits definidos nos serviços Java.
- [ ] securityContext + imagePullPolicy nos manifests.
- [ ] Infra com liveness; NetworkPolicy/PDB decididos (implementados ou registrados).
- [ ] Manifestos validam (dry-run/kubeconform).

## Notas

- D-016 já fechou memoria (apps 512Mi, infra 256Mi) — não reabrir; esta task só adiciona
  CPU + probes + securityContext.
- `emptyDir` na infra (efêmero) é documentado (D-010) — não muda aqui.
- Related: D-026 (registry) — task 14; `imagePullPolicy` interage com a armadilha do
  `:local` (cache no node do kind, sem re-pull).
