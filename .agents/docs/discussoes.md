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

**Status:** Resolvido — opção (a) implementada na Fase 3 / Task 03: `payments.idempotency_key` UNIQUE no banco do payment-service (simples e durável); retry com a mesma key devolve a cobrança existente (`deduplicated=true`). Cache Redis (opção (b)) fica para endurecimento futuro se necessário.

---

## D-004 — Testes de contrato: consumer-driven (Pact) vs golden files?

**Contexto:** Fase 5 pede "testes de contrato" entre serviços gRPC.

**Opções:**
- (a) Pact/consumer-driven (pesado, mas real).
- (b) Validação de `.proto` + testes de integração com stubs (mais leve).

**Status:** Fechado como **(b)**. Motivo: Pact exige broker + ferramenta de verificação de provider (pesado para o estudo); a validação do contrato via `.proto` + testes de integração in-process/localhost com stubs cobre o objetivo (detectar drift de `.proto`) com custo muito menor. Implementado na Fase 5 / Task 04 no módulo `order` (contratos críticos: order→catalog ReserveStock/ReleaseStock, order→payment Charge/Refund, order-as-server CreateOrder/GetOrder/ListOrders). Cada teste faz round-trip gRPC real (servidor localhost + client stub) E valida o descritor do `.proto` (nomes/numbers/tipos dos campos) — mudar o `.proto` quebra o teste.

---

## D-005 — Notificações simuladas: log/console vs persistir e "enviar" no banco?

**Contexto:** `notification-service` consome eventos e simula envio. O plano diz "log/console", mas há tabela `notifications`.

**Opções:**
- (a) Só log/console (stateless).
- (b) Persistir em `notifications` + log (histórico consultável via ListNotifications).

**Status:** Resolvido — opção (b). Os critérios da task 05 exigem persistência + `ListNotifications`, o que só a opção (b) atende. Implementado na Task 05: consume evento → log/console (simulação, ADR-009) + persiste em `notifications` (banco próprio, ADR-004).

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

## D-008 — Registro da dor do monólito (Fase 1 concluída)

**Contexto:** A Fase 1 construiu o monólito de referência (módulo `monolith`: auth/catalog/cart/order/payment/notification num único processo + Postgres único `estudo` com 11 tabelas via Flyway). As dores do `ROADMAP.md` §1 foram sentidas na prática:

1. **Deploy único** — qualquer mudança exige redesployar tudo. Exemplo real: adicionar o campo `stock`/tabela `stock` (task 02) obrigou a reconstruir o POM raiz, o módulo inteiro e reiniciar o único processo (porta 8085); não há como publicar só o catálogo.
2. **Schema gigante compartilhado** — acoplamento de dados. Exemplo real: as 11 tabelas vivem no mesmo banco `estudo`; `cart_items.product_id` e `orders.user_id` são FKs para tabelas de "outros domínios" — a extração do cart-service precisará cortar essas FKs (ver questão de rollback de Flyway nas Questões abertas).
3. **Escala acoplada** — pico de leitura de catálogo exige escalar o app inteiro. Exemplo: `ListProducts` roda no mesmo processo que checkout/pagamento; escalar catálogo = escalar auth/cart/order/payment junto.
4. **Falta de isolamento de falhas** — um bug derruba o fluxo. Exemplo real: `PaymentService.charge` tem `Thread.sleep(200)` dentro do checkout transacional (`@Transactional`); uma falha no payment rollbacka o pedido inteiro e derruba o request; não há compensação.
5. **Times bloqueados** — um repo/schema = conflitos e fila de merge. Exemplo: dois "times" editando a mesma migration `V1__schema_inicial.sql` e o mesmo `pom.xml` do módulo colidem no mesmo arquivo.

**Opções (como resolver cada dor na extração):**
- Deploy único → **deployável por serviço**: cada serviço (auth, catalog, cart, order, payment, notification) publica seu próprio artefato (Fases 2–6).
- Schema gigante → **Postgres por serviço** (ADR-004): cada serviço dono do seu schema — auth→`users`; catalog→`products/categories/stock`; cart→`carts/cart_items`; order→`orders/order_items/order_events`; payment→`payments`; notification→`notifications`. Cortar FKs cross-domínio (gRPC/eventos no lugar).
- Escala acoplada → **catalog-service escala sozinho** (leitura pesada), com cache Redis + paginação (extra didático do plano).
- Falta de isolamento → **gRPC com deadlines/retries + saga orquestrada** no order-service com compensação (D-002 fechado: orquestrador).
- Times bloqueados → **mono-repo com módulo por serviço** (ADR-008) + schema próprio: cada time mexe só no seu módulo/migration.

**Status:** Registrado. Serve de referência (baseline) para a extração das Fases 2–6; cada dor mapeada ao serviço que a resolve.

---

## D-009 — Organização das pastas de apoio à IA: prefixo por pasta vs `.agents/` único

**Contexto:** O repo é documentação-first e usa `docs/` e `plans/` como conteúdo central. A dúvida foi como organizar as pastas que auxiliam o desenvolvimento guiado por IA — esconder com prefixo de ponto, agrupar, ou manter visíveis.

**Opções:**
- (a) Prefixo de ponto por pasta (`.docs/`, `.plans/`) — esconde cada pasta, mas fere a semântica (ponto = config de ferramenta/máquina) e muitas ferramentas/agents omitem dot-dirs por default, reducing discoverability.
- (b) Agrupar tudo sob `.agents/` (`.agents/docs/`, `.agents/plans/`) — raiz limpa, semântica clara ("meta/IA"),discoverável via `AGENTS.md`.
- (c) Manter visíveis sem ponto (`docs/`, `plans/`) — status quo.

**Status:** Fechado como **(b) `.agents/`**. Motivo: limpa a raiz sem misturar "config de ferramenta" com "conteúdo"; a regra 8 do `AGENTS.md` codifica `.agents/` como pasta padrão de arquivos de auxílio à IA. Movido via `git mv` (histórico preservado) e referências atualizadas em todos os `.md`. Reabrir só com novo ADR.

---

## D-010 — Kubernetes no escopo do estudo (Fase 6, task 01): vale a pena?

**Contexto:** A Fase 6 é marcada como opcional no plano. A task 01 pede colocar os serviços em Kubernetes com deploy/escala isolados. A dúvida é o custo/benefício de manter manifests + runtime local (kind) no repositório de estudo, dado que o foco pedagógico são microsserviços (extração, gRPC, saga, eventos), não orquestração.

**Opções:**
- (a) Manter Kubernetes com manifests em `k8s/` (Deployments/Services por serviço, infra no cluster) — reforça "deployável por serviço" na prática e exercita probes/escala, mas adiciona dependência de Docker/kind ao setup local.
- (b) Pular Kubernetes e usar só docker-compose já existente — mais simples, mas perde o exercício de orquestração (probes, escala isolada, secrets).
- (c) H elm/chart — mais "produção-like", porém mais complexidade que o estudo pede.

**Status:** Escolhida **(a)** — manifests em `k8s/` + runtime **kind** (cluster `estudo`), sem Helm. Motivo: a task está no plano (não é extra), valida deploy/escala isolados que os planos das Fases 2–6 pressupõem, e o custo é baixo (imagens via boot jar + Dockerfile por módulo; hosts gRPC já parametrizados). Dados em `emptyDir` (efêmeros) — bastam para o estudo. Reabrir só com novo ADR.

---

## Questões abertas (sem opção definida)

- Como simular atraso/falha aleatórios no gateway de pagamento de forma **reproduzível** nos testes?
- Qual estratégia de rollback de Flyway ao **recolher tabelas do monólito** durante a extração (Fase 2/3)?
- Como verificar "nenhum serviço acessa banco do vizinho" de forma automatizada (rede isolada por compose? regra de firewall?)?