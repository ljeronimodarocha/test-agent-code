# Task 01 — Kubernetes

**Plano:** `.agents/plans/fase-6-producao-like/plano.md`
**Status:** pendente
**Dependências:** Fase 5

## Objetivo

Colocar os serviços em Kubernetes com deploy isolado por serviço.

## Passos

1. Escolher o runtime local (ex.: kind/minikube) e criar os manifests (Deployment + Service por serviço).
2. Definir ConfigMaps/Secrets para config e segredos (DB, broker, JWT).
3. Mapear os bancos/broker (Postgres por serviço, RabbitMQ) no cluster.
4. Aplicar os manifests e validar que cada serviço sobe e responde isoladamente.
5. Testar escala de um serviço (ex.: catalog) sem mexer nos outros.

## Critérios de aceitação

- [ ] Serviços deployed no Kubernetes e respondendo.
- [ ] Deploy isolado por serviço confirmado.
- [ ] Escala de um serviço verificada isoladamente.

## Notas

Parte opcional. Reusa health/actuator da Fase 5. Avaliar se vale no escopo do estudo (registrar em `.agents/docs/discussoes.md`).