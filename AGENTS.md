# AGENTS.md — Guia do Projeto

Este arquivo orienta agentes de IA (e humanos) sobre como o projeto está organizado e como trabalhar nele. **Leia este arquivo antes de agir.**

## 1. O que é este projeto

Plano de estudo prático de **microsserviços**: um e-commerce simplificado (auth, catalog, cart, order, payment, notification) que começa como monólito e é extraído gradualmente para microsserviços.

O repositório é **documentação-first**: o código emerge das tasks dos planos. Toda informação tem um lugar definido abaixo — não espalhe documentação avulsa.

**Stack-alvo (decisões fechadas — ver `.agents/docs/decisoes-tecnicas.md`):**
- Java 21 + Spring Boot 3
- gRPC entre serviços (síncrono), RabbitMQ (eventos assíncronos)
- Postgres por serviço + Flyway
- JWT validado no gateway, propagado nos metadados gRPC
- Notificações simuladas (log/console), com DLQ e retry/backoff

## 2. Mapa da informação

| Caminho | Conteúdo | Quando usar |
|---|---|---|
| `ROADMAP.md` | Plano mestre — fonte da verdade das decisões fechadas | Consultar antes de duvidar de qualquer coisa |
| `ARCHITECTURE.md` | Arquitetura-alvo: serviços, comunicação, infra, fluxo de checkout | Referência de design |
| `.agents/` | Pasta padrão de arquivos que auxiliam o desenvolvimento guiado por IA | Ver regra 8 |
| `.agents/docs/README.md` | Índice da pasta `.agents/docs/` | Ponto de entrada da documentação |
| `.agents/docs/visao-geral.md` | Visão geral, escopo, critérios de sucesso | Onboarding |
| `.agents/docs/discussoes.md` | Trade-offs, dúvidas e questões abertas | **Registrar novas dúvidas aqui** |
| `.agents/docs/decisoes-tecnicas.md` | ADRs — decisões fechadas | Não reabrir sem novo ADR |
| `.agents/plans/<fase>/plano.md` | Escopo, entregáveis e critérios de sucesso da fase | Antes de implementar a fase |
| `.agents/plans/<fase>/tasks/*.md` | Unidades executáveis com checklist | Uma task por vez |
| `e2e/` | Testes E2E com Playwright (Fase 8) — suíte API-only contra o gateway | Antes de rodar/estender os testes E2E |
| `ui/` | UI front-end (Fase 9) — SPA React+Vite+TS (área cliente + área admin) | Antes de rodar/estender a UI |

## 3. Estrutura de pastas

```
test-agent-code/
├── AGENTS.md                     # este arquivo — regras de trabalho
├── ROADMAP.md                    # plano mestre (fonte das decisões fechadas)
├── ARCHITECTURE.md               # arquitetura-alvo do estudo
├── README.md                     # guia de entrada (build, serviços, UI, E2E, fluxo de trabalho)
├── docker-compose.yml            # infra-only: RabbitMQ + Postgres por serviço + Redis
├── pom.xml                       # mono-repo Maven — um módulo por serviço
├── .gitignore
├── .github/workflows/            # CI por serviço (ci-per-service.yml)
├── .tools/                       # JDK/Maven/kind/kubectl locais (gitignored) + env.sh
├── ci/                           # pipeline.sh, affected-services.sh, check-protos.sh
├── k8s/                          # manifests: namespace, secret, infra, apps, observabilidade, ui
├── auth/ catalog/ cart/ order/ payment/ notification/ gateway/   # serviços (módulos Maven)
├── monolith/                     # monólito de referência (Fase 1)
├── grpc-lab/ jwt-lab/ rabbitmq-lab/   # labs das Fundações (Fase 0)
├── e2e/                          # testes E2E Playwright (Fases 8/9) + harness/
├── ui/                           # SPA React+Vite+TS (Fase 9)
└── .agents/                      # pasta padrão para arquivos que auxiliam o desenvolvimento guiado por IA
    ├── README.md                 # índice da pasta .agents/
    ├── docs/                     # documentação, discussões e escolhas técnicas
    │   ├── README.md             # índice dos docs
    │   ├── visao-geral.md        # visão geral, escopo e critérios de sucesso
    │   ├── discussoes.md         # trade-offs, dúvidas e questões abertas
    │   └── decisoes-tecnicas.md  # ADRs — decisões fechadas
    ├── load-tests/               # ScaleCheck.java (escala do catalog), fase-5-load-catalog.js (k6)
    └── plans/                    # um plano por fase; cada plano tem pasta tasks/
        ├── fase-0-fundacoes/
        │   ├── plano.md
        │   └── tasks/
        │       ├── 01-setup-monorepo.md
        │       ├── 02-infra-docker-compose.md
        │       ├── 03-lab-grpc.md
        │       ├── 04-lab-jwt.md
        │       └── 05-lab-rabbitmq.md
        ├── fase-1-monolito/
        │   ├── plano.md
        │   └── tasks/
        │       ├── 01-app-monolito.md
        │       ├── 02-schema-flyway.md
        │       └── 03-registro-da-dor.md
        ├── fase-2-extracao-auth-catalog/
        │   ├── plano.md
        │   └── tasks/
        │       ├── 01-extrair-auth-service.md
        │       └── 02-extrair-catalog-service.md
        ├── fase-3-eventos-saga/
        │   ├── plano.md
        │   └── tasks/
        │       ├── 01-extrair-cart-service.md
        │       ├── 02-extrair-order-service.md
        │       ├── 03-extrair-payment-service.md
        │       ├── 04-saga-checkout.md
        │       └── 05-eventos-e-notification.md
        ├── fase-4-gateway-seguranca/
        │   ├── plano.md
        │   └── tasks/
        │       ├── 01-gateway-rest-para-grpc.md
        │       ├── 02-jwt-propagacao-metadata.md
        │       └── 03-autorizacao-por-rotas.md
        ├── fase-5-endurecimento/
        │   ├── plano.md
        │   └── tasks/
        │       ├── 01-health-e-logs.md
        │       ├── 02-deadlines-retries-backoff.md
        │       ├── 03-idempotencia-payment.md
        │       ├── 04-testes-de-contrato.md
        │       └── 05-load-test-catalog.md
        ├── fase-6-producao-like/
        │   ├── plano.md
        │   └── tasks/
        │       ├── 01-kubernetes.md
        │       ├── 02-cicd-por-servico.md
        │       └── 03-observabilidade.md
        ├── fase-7-refatoramento-jwt-lab/
        │   ├── plano.md
        │   └── tasks/
        │       ├── 01-organizacao-modulo.md
        │       ├── 02-legibilidade-cenarios.md
        │       ├── 03-performance-validacao.md
        │       └── 04-testes-junit.md
        ├── fase-8-e2e-playwright/
        │   ├── plano.md
        │   └── tasks/
        │       ├── 01-scaffold-e2e.md
        │       ├── 02-harness-stack.md
        │       ├── 03-cleanup-dados.md
        │       ├── 04-e2e-fluxo-feliz.md
        │       ├── 05-e2e-falha-e-idempotencia.md
        │       └── 06-e2e-auth-autorizacao.md
        ├── fase-9-ui-front-end/
        │   ├── plano.md
        │   └── tasks/
        │       ├── 01-extensoes-backend.md
        │       ├── 02-scaffold-ui.md
        │       ├── 03-area-cliente.md
        │       ├── 04-area-admin.md
        │       ├── 05-container-k8s.md
        │       └── 06-e2e-browser.md
        ├── fase-10-consolidacao/
        │   ├── plano.md
        │   └── tasks/
        │       ├── 01-ci-branch-e-ui.md
        │       ├── 02-consistencia-docs.md
        │       ├── 03-check-protos.md
        │       ├── 04-logging-e-bridge.md
        │       ├── 05-ui-quick-fixes.md
        │       └── 06-e2e-harness.md
        └── fase-11-endurecimento-pos-consolidacao/
            ├── plano.md
            └── tasks/
                ├── 01-integrar-fase-10.md
                ├── 02-consistencia-docs.md
                ├── 03-saga-pos-commit.md
                ├── 04-estoque-atomico.md
                ├── 05-gateway-monolith-corretividade.md
                ├── 06-payment-transacao.md
                ├── 07-ui-sessao-nginx.md
                ├── 08-secrets-config.md
                ├── 09-k8s-probes-recursos.md
                ├── 10-testes-unitarios.md
                ├── 11-testes-contrato.md
                ├── 12-e2e-flakiness.md
                ├── 13-ci-higiene.md
                ├── 14-registry-canonic.md
                └── 15-consolidacao.md
```

## 4. Regras de trabalho (para agentes)

1. **Ordem de leitura antes de agir:** `AGENTS.md` → `ROADMAP.md` → `ARCHITECTURE.md` → plano da fase atual (`plano.md` + tasks).
2. **Uma task por vez.** Atualize o campo `Status:` no topo da task: `pendente` → `em-andamento` → `concluída`. Ao mudar para `concluída`, marque os critérios de aceitação (`- [ ]` → `- [x]`) e registre evidências na seção **Notas**.
3. **Não reabra decisões fechadas** sem criar um novo ADR em `.agents/docs/decisoes-tecnicas.md` e discutir em `.agents/docs/discussoes.md`.
4. **Dúvidas e trade-offs** vão para `.agents/docs/discussoes.md` (formato: contexto → opções → status).
5. **Consistência:** mudança na arquitetura deve refletir em `ARCHITECTURE.md` e, se mudar decisão, no plano mestre + ADR.
6. **Idioma:** português (pt-BR). Nomes de arquivos/pastas: kebab-case, minúsculas, sem acentos.
7. **Escopo:** as tasks só cobrem o que está nos planos; não implemente "extras" sem registrar em `discussoes.md`.
8. **Pasta padrão para arquivos de auxílio à IA:** todo arquivo que um agente criar para auxiliar o desenvolvimento guiado por IA (rascunhos, notas de trabalho, checklists de acompanhamento, artefatos gerados, etc.) deve viver em `.agents/`. Não espalhe arquivos avulsos na raiz; a raiz fica só para os documentos-mestre (`AGENTS.md`, `ROADMAP.md`, `ARCHITECTURE.md`, `README.md`).
9. **Branch por fase + MR:** ao iniciar a implementação de uma fase (plano pronto), criar a branch `feature/<fase>-<slug>` — kebab-case, minúsculas, sem acentos (regra 6) — declarada no plano da fase. Todas as alterações da fase acontecem nessa branch; ao final, commit, push e abrir um MR para `master`. A `master` não recebe alterações diretas durante a implementação da fase.

## 5. Convenção de arquivo de task

Todo arquivo em `.agents/plans/<fase>/tasks/` segue este template:

```markdown
# Task NN — <título>

**Plano:** `.agents/plans/<fase>/plano.md`
**Status:** pendente
**Dependências:** <tasks ou infra necessárias; use "—">

## Objetivo
<o que esta task entrega, em 1–3 linhas>

## Passos
1. <passo concreto e verificável>

## Critérios de aceitação
- [ ] <checklist verificável>

## Notas
<descobertas, referências, dúvidas — promova para .agents/docs/discussoes.md quando aplicável>
```