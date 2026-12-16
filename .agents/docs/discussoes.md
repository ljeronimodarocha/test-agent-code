# Discussões e Trade-offs

Registro de dúvidas, trade-offs e questões abertas. Formato por entrada: **contexto → opções → status**.

> Regra (ver `AGENTS.md` §4): dúvidas novas entram aqui. Decisões fechadas vão para `decisoes-tecnicas.md`.

---

## D-001 — Monólito de referência: vale a pena construir mesmo sendo "descartável"?

**Contexto:** A Fase 1 cria um monólito com tudo + um banco só para "sentir a dor" (deploy, schema, escala). Depois ele é desmontado/extraído.

**Opções:**
- (a) Construir o monólito completo e depois extrair (mais realista, mais tempo).
- (b) Pular o monólito e ir direto aos serviços (mais rápido, perde a dor visceral).

**Status:** Aberto. Plano mestre escolheu (a). Vale discutir se o tempo da Fase 1 se paga na prática.

---

## D-002 — Orquestração da saga: orquestrador (order-service) vs coreografia (eventos)

**Contexto:** Pedido→pagamento precisa de compensação (cancelar/estornar). O plano mestre usa **orquestrador** no `order-service`.

**Opções:**
- (a) Orquestração central no `order-service` (mais fácil de auditar/raciocinar).
- (b) Coreografia via eventos RabbitMQ (mais desacoplado, mais difícil de rastrear).

**Status:** Fechado como (a) para o estudo (didático). Reabrir só com novo ADR.

---

## D-003 — Idempotência no payment: onde guardar a idempotency key?

**Contexto:** Retry de `Charge` não deve duplicar cobrança. O proto leva um `idempotency_key`.

**Opções:**
- (a) Unicidade no banco (`payments.idempotency_key` UNIQUE) — simples e durável.
- (b) Cache Redis com TTL — mais rápido, mas perde em restart.

**Status:** Aberto. Tendência: (a) para o estudo; discutir antes da Fase 3/5.

---

## D-004 — Testes de contrato: consumer-driven (Pact) vs golden files?

**Contexto:** Fase 5 pede "testes de contrato" entre serviços gRPC.

**Opções:**
- (a) Pact/consumer-driven (pesado, mas real).
- (b) Validação de `.proto` + testes de integração com stubs (mais leve).

**Status:** Aberto. Decidir antes da Fase 5.

---

## D-005 — Notificações simuladas: log/console vs persistir e "enviar" no banco?

**Contexto:** `notification-service` consome eventos e simula envio. O plano diz "log/console", mas há tabela `notifications`.

**Opções:**
- (a) Só log/console (stateless).
- (b) Persistir em `notifications` + log (histórico consultável via ListNotifications).

**Status:** Aberto. O plano menciona tabela `notifications` e `ListNotifications`, o que sugere (b). Clarificar.

---

## D-006 — Build tool: Maven vs Gradle

**Contexto:** O mono-repo (ADR-008) precisa de um build unificado com módulo por serviço. A task 01 da Fase 0 pede decidir e registrar.

**Opções:**
- (a) Maven — padrão no ecossistema Spring Boot, POM raiz + módulos, plugin protobuf/grpc bem documentado.
- (b) Gradle — mais rápido e flexível, mas curva de aprendizado maior e menos "default" em tutoriais Spring.

**Status:** Fechado como **(a) Maven**. Motivo: é o default do Spring Boot e o setup de gRPC/protobuf é mais didático. Reabrir só com novo ADR.

---

## D-007 — Refatoramento do jwt-lab: TokenService estático vs componente instanciado

**Contexto:** A Fase 7 refatora o `jwt-lab` (organização/legibilidade/performance). O `TokenService` atual é utilitário 100% estático com configuração hardcoded. Na Fase 2 o auth-service emissário e na Fase 4 o gateway validador precisarão reutilizar esse código.

**Opções:**
- (a) Manter a API estática (mínimo de mudança; lab simples; a decisão de extração fica para a Fase 2).
- (b) Transformar em componente instanciado com configuração injetada (prepara a extração para o auth-service, mas aumenta o escopo do lab).

**Status:** Aberto. Tendência: (a) para a Fase 7 (só reorganiza/otimiza, preservando a API atual); decidir (b) antes da Fase 2, quando o auth-service for extraído.

---

## Questões abertas (sem opção definida)

- Como simular atraso/falha aleatórios no gateway de pagamento de forma **reproduzível** nos testes?
- Qual estratégia de rollback de Flyway ao **recolher tabelas do monólito** durante a extração (Fase 2/3)?
- Como verificar "nenhum serviço acessa banco do vizinho" de forma automatizada (rede isolada por compose? regra de firewall?)?