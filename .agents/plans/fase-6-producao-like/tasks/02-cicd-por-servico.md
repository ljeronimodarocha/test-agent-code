# Task 02 — CI/CD por serviço

**Plano:** `.agents/plans/fase-6-producao-like/plano.md`
**Status:** pendente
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

- [ ] Pipeline roda build + teste por serviço.
- [ ] Deploy isolado (mudança em um serviço não redeploya os outros).
- [ ] Imagens publicadas por serviço.

## Notas

Parte opcional. Ligada a ADR-008 (mono-repo); aqui se exercita o build/deploy por serviço dentro do mono-repo.