# Plano — Fase 1: Monólito de referência

**Fonte:** `ROADMAP.md` §5 (Fase 1)
**Duração estimada:** 2 dias
**Pré-requisitos:** Fase 0 (mono-repo + infra)

## Objetivo

Construir um app Spring Boot **com tudo** (auth, catalog, cart, order, payment, notification) + **um banco único**, para sentir a dor do monólito (deploy único, schema gigante, escala acoplada, falha em cascata).

## Entregáveis

- Um módulo `monolith` no mono-repo com todos os fluxos do e-commerce.
- Um Postgres único com o schema completo (Flyway).
- Registro escrito das dores sentidas (para embasar a extração da Fase 2).

## Tasks

| # | Task | Depende de | Status |
|---|---|---|---|
| 01 | [App monolítico](tasks/01-app-monolito.md) | Fase 0 | **concluída** |
| 02 | [Schema com Flyway](tasks/02-schema-flyway.md) | 01 | **concluída** |
| 03 | [Registro da dor](tasks/03-registro-da-dor.md) | 01, 02 | **concluída** |

## Critérios de sucesso da fase

- [x] Um único app Spring Boot sobe e atende o fluxo: registrar → carrinho → checkout → pagamento → notificação.
- [x] Um único Postgres contém todas as tabelas do domínio.
- [x] Documento de "dor" escrito, citando deploy, schema compartilhado e escala acoplada.

## Referências

- `ROADMAP.md` §1 (problemas do monólito) e §5 (Fase 1).
- `.agents/docs/discussoes.md` D-001 (vale a pena construir o monólito).