# Task 05 — Container da UI (nginx) + manifest k8s

**Plano:** `.agents/plans/fase-9-ui-front-end/plano.md`
**Status:** pendente
**Dependências:** 02, 03, 04

## Objetivo

Containerizar a UI (Dockerfile multi-stage: build node → nginx servindo estático + proxy `/api` ao gateway) e implantar no cluster kind via `k8s/ui.yaml` (Deployment + Service).

## Passos

1. `ui/Dockerfile`: multi-stage — `node:*-alpine` builda (`npm ci && npm run build`) → `nginx:alpine` servindo `dist/`.
2. `ui/nginx.conf`: servir estático + `location /api/ { proxy_pass http://gateway:8088/; }` (remove o prefixo `/api`; service name intra-cluster `gateway`, porta 8088).
3. `k8s/ui.yaml`: Deployment (imagem `estudo/ui`, resources no padrão das outras fases — nginx é leve, ex. 128Mi request=limit) + Service ClusterIP.
4. Build da imagem + carga no cluster (kind load docker-image ou registry estudo-registry:5000 — mesmo padrão das outras fases).
5. `kubectl apply -f k8s/ui.yaml`; aguardar rollout.
6. Validar: port-forward ao service da UI → login funciona via proxy nginx (gateway intra-cluster).

## Critérios de aceitação

- [ ] `ui/Dockerfile` + `nginx.conf` existem; imagem builda.
- [ ] `k8s/ui.yaml` aplicado; pod Running; Service alcançável.
- [ ] UI serve estático + proxya `/api` ao gateway (login 200 via proxy).
- [ ] Nenhum manifest outro alterado (deploy isolado).

## Notas

- O service do gateway no k8s é `gateway:8088` (k8s/gateway.yaml) — alvo do proxy do nginx.
- Resources: nginx leve (~128Mi request=limit); D-016 (512Mi) aplica-se aos apps Java, não ao nginx.
- Carga da imagem no kind: seguir o padrão existente (registry local ou kind load).