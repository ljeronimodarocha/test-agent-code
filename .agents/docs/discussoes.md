# Discussões e Trade-offs

Registro de dúvidas, trade-offs e questões abertas. Formato por entrada: **contexto → opções → status**.

> Regra (ver `AGENTS.md` §4): dúvidas novas entram aqui. Decisões fechadas vão para `decisoes-tecnicas.md`.

---

## D-001 — Monólito de referência: vale a pena construir mesmo sendo "descartável"?

**Contexto:** A Fase 1 cria um monólito com tudo + um banco só para "sentir a dor" (deploy, schema, escala). Depois ele é desmontado/extraído.

**Opções:**
- (a) Construir o monólito completo e depois extrair (mais realista, mais tempo).
- (b) Pular o monólito e ir direto aos serviços (mais rápido, perde a dor visceral).

**Status:** Resolvido. A opção (a) foi implementada: o monólito foi construído (Fase 1) e extraído gradualmente (Fases 2–3). A dor foi registrada na prática (D-008) e cada dor mapeada ao serviço que a resolve — o tempo da Fase 1 se pagou.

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

**Status:** Resolvido. A opção (b) materializou-se na extração real: o auth-service emite/valida com TokenService instanciado e configuração própria, e o gateway usa `TokenService` como `@Component` (`gateway/.../security/TokenService.java`). A Fase 7 reorganizou/otimizou o jwt-lab preservando a API estática do lab; a decisão (b) ficou resolvida na Fase 2 (extração do auth-service).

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

## D-011 — Fase 8: testes E2E com Playwright — escopo e orquestração da stack

**Contexto:** A Fase 8 é uma extensão além do `ROADMAP.md` §5 (Fases 0–7), justificada pelos critérios de sucesso do §7 (fluxo completo + compensação da saga). Precisa-se decidir (i) o modo do teste E2E (não há UI — tudo backend REST) e (ii) como orquestrar a stack durante os testes.

**Opções (modo do teste):**
- (a) API E2E via Playwright request API (sem browser) — testa o fluxo integrado real pelo gateway (REST→gRPC→serviços→RabbitMQ→notificação).
- (b) Criar UI mínima + browser (Chromium) — mais fiel a "browser E2E", mas cria artefato novo e mais trabalho.
- (c) Híbrido.

**Opções (orquestração da stack):**
- (a) Usar o cluster **kind `estudo` existente** (já deployed com tudo rodando) + `kubectl port-forward` do gateway 8088.
- (b) docker-compose infra + processos Java locais.
- (c) Containerizar os serviços no compose.

**Status:** Fechado. Modo = **(a) API-only** (sem browser). Orquestração = **(a) cluster kind existente** — o cluster já está de pé com 15 deployments (Fase 6), reusa tudo (incl. observabilidade) e é o caminho menos invasivo. Gateway é ClusterIP → port-forward obrigatório. Escopo coberto: fluxo feliz + falha (compensação da saga) + auth/autorização + idempotência. Suíte na raiz `e2e/`; fase em `.agents/plans/fase-8-e2e-playwright/`. Reabrir só com novo ADR.

---

## D-012 — Usuário ADMIN para testes de autorização (Fase 8)

**Contexto:** O `register` do gateway (`AuthAdapter`) só envia email+password (não passa `role`) → registro via API sempre vira USER. Não há ADMIN no banco. Os testes de autorização precisam de um usuário ADMIN (rota `products-create` exige role ADMIN).

**Opções:**
- (a) **Seed ADMIN via psql no harness** (bcrypt de senha fixa, `ON CONFLICT DO NOTHING`) — sem alterar código das fases concluídas.
- (b) Linha no `AuthAdapter` do gateway para passar `role` opcional do corpo JSON (o proto `auth.proto` já suporta `role = 3`) → registra ADMIN via API.
- (c) Ambos.

**Status:** Fechado como **(a)** — seed via psql no harness (D-011). Motivo: não toca o código da Fase 4 (decisão fechada); determinístico e idempotente. A opção (b) (role no register) fica registrada como alternativa, **não aplicada**. Reabrir só com novo ADR.

---

## D-013 — Verificação de idempotência no E2E (Fase 8)

**Contexto:** O dedup do `Charge` acontece no gRPC do payment-service (idempotency key `order-<id>`, UNIQUE no banco — ADR-007/D-003), **não exposto na borda REST**. Replay direto via REST não reproduz o dedup.

**Opções:**
- (a) **Assert no banco (psql)** — 1 linha de payment por pedido, `idempotency_key` única — + cenário de retry/backoff (payment down → UNAVAILABLE retries → CANCELLED; recupera → checkout OK).
- (b) Assert no banco + replay gRPC de dedup (script/grpcurl) — mais completo, mais setup.
- (c) Pular idempotência no E2E (fica nos testes Java da Fase 5).

**Status:** Fechado como **(a)**. Motivo: o dedup gRPC direto já está coberto pelos testes Java da Fase 5 / Task 03 (`IdempotencyClient`, port 9094); no E2E basta assert no banco + observar o retry em UNAVAILABLE. Reabrir só com novo ADR.

---

## D-014 — Limpeza dos dados inseridos pelos testes (Fase 8)

**Contexto:** O cluster kind tem dados residuais de execuções anteriores (users/orders/notifications das Fases 5–6). Os testes criam dados novos. Precisa-se limpar os dados criados pelos testes sem perder o seed (categories/produtos de referência).

**Opções:**
- (a) **Cascade por `runId` via psql** em cada banco de serviço — remove só os dados taggeados com o `runId` (users por email, products por name, orders/cart/payments/notifications por user_id/order_id), preservando o seed; idempotente.
- (b) TRUNCATE das tabelas — limpa tudo, mas perde o seed e dados residuais úteis.
- (c) Sem limpeza — acumula dados a cada run.

**Status:** Fechado como **(a)** — cascade por `runId` (ver plano da Fase 8, seção "Limpeza de dados"). user_ids/order_ids coletados antes dos deletes downstream; `cart_items`/`order_items`/`order_events` cascata via FK ON DELETE CASCADE; notifications por regex `"order_id":<id>[,}]` no payload JSON. Roda antes (baseline) e depois (teardown) de cada execução. Reabrir só com novo ADR.

## D-015 — Baseline do `--reset-stock` no cleanup E2E (Fase 8 / Task 03)

**Contexto:** O flag `--reset-stock` do `harness/cleanup.sh` restaura o estoque do seed ao "baseline", mas o seed (categories `eletronicos`/`geral` + produtos de referência `Teclado mecanico` e `Mouse sem fio`, criados manualmente nas fases anteriores) não tem registro em SQL/código no repo — os valores originais de estoque não são conhecidos (hoje: 1 e 3, parcialmente consumidos por runs manuais).

**Opções:**
- (a) **Baseline fixo (quantity=10)** para produtos não taggeados (`name NOT LIKE 'e2e-%'`) — determinístico e simples; valor arbitrário.
- (b) Restaurar valores "originais" por produto — inviável (sem histórico).
- (c) Omitir o flag — estoque do seed acumula consumo entre runs.

**Status:** Fechado como **(a)** — `UPDATE stock SET quantity = 10 WHERE product_id IN (SELECT id FROM products WHERE name NOT LIKE 'e2e-%')`. As specs criam produtos próprios com estoque conhecido (`helpers/data.ts`), logo o estoque do seed só afeta higiene. Reabrir só com novo ADR.

---

## D-016 — Limit de memória dos pods no cluster (apps Java: 256Mi → 512Mi)

**Contexto:** outro agent limitou os pods a `resources 256Mi` + `JAVA_TOOL_OPTIONS=-XX:MaxRAMPercentage=60` (mudança em `k8s/`). Os **6 apps Java OOMKillaram (exit 137)**: footprint real medido ~500–590Mi/pod (pods antigos sem limit); heap a 60% (153Mi) + off-heap (metaspace/netty-gRPC/code cache ~200Mi) estoura 256Mi. Infra (postgres/rabbitmq/redis) e observabilidade rodam bem em 256Mi (rabbitmq ~240Mi/256Mi, apertado mas funcional). Baixar o heap para 50% ainda OOMou (só gateway/payment sobreviveram) — o off-heap quase sozinho ocupa ~200Mi.

**Opções:**
- (a) **Subir apps para 512Mi** (heap 50% = 256Mi + off-heap ~200Mi = ~456Mi, com folga) — reflete o footprint real (~500Mi).
- (b) Forçar caber em 256Mi (`MaxRAMPercentage=30` + `MaxMetaspaceSize`/`MaxDirectMemorySize`) — respeita os 256MB, mas frágil (risco de GC pressure / OOM de metaspace ou buffer direto).
- (c) Só baixar o heap% dentro de 256Mi — insuficiente (off-heap sozinho já nearly enche 256Mi).

**Status:** Fechado como **(a)** — apps (`auth/cart/catalog/gateway/notification/order/payment`) → `resources 512Mi` (request=limit) + `MaxRAMPercentage=50`; **infra/observabilidade mantidos em 256Mi** (rodam bem). 7 apps `1/1 Running`. Motivo: os apps precisam ~500Mi reais; 256Mi é ~metade. Reabrir só com novo ADR.

---

## D-017 — Fluxo de trabalho: branch por fase + MR

**Contexto:** O repo foi publicado no GitHub (`git@github.com:ljeronimodarocha/test-agent-code.git`). Como versionar as implementações das fases (features)?

**Opções:**
- (a) Commit direto na `master` — simples, mas sem isolamento nem revisão.
- (b) Branch por fase (`feature/<fase>-<slug>`) + MR ao final — isola a fase, `master` estável, um MR por fase.
- (c) Branch por task + MR por task — mais granular, mais MRs.

**Status:** Fechado como **(b)** — branch por fase + MR. Motivo: granularidade da fase (unidade dos planos) com simplicidade (um MR por fase). Nome kebab-case, minúsculas, sem acentos (regra 6). Codificado na regra 9 do `AGENTS.md` + ADR-011. Reabrir só com novo ADR.

---

## D-018 — Stack do front-end da UI (Fase 9)

**Contexto:** A Fase 9 cria uma UI (front-end) para o e-commerce em microsserviços. O estudo é 100% Java backend; a stack do front-end precisava ser decidida.

**Opções:**
- (a) React + Vite + TypeScript — padrão de mercado, SPA simples, bom ecossistema para testes browser.
- (b) Vue 3 + Vite — alternativa equivalente.
- (c) JavaScript puro sem build (nginx estático) — mais simples, harder de escalar.
- (d) Next.js — SSR/full-stack, pesado para uma SPA que consome gateway REST.

**Status:** Fechado como **(a)** — React + Vite + TypeScript (SPA) em `ui/`. Motivo: padrão de mercado e melhor suporte aos testes browser E2E da fase. ADR-012.

---

## D-019 — Escopo da área admin (Fase 9)

**Contexto:** "Administra tudo que já existe" — além do CRUD de produtos (já exposto), não há endpoints de usuários, todos os pedidos nem pagamentos na borda REST.

**Opções:**
- (a) Só endpoints existentes — admin gerencia apenas produtos; sem mudança no backend.
- (b) Estender o gateway com rotas admin (`/admin/users`, `/admin/orders`, `/admin/payments`) + novos RPCs (`ListUsers`, `ListAllOrders`, `ListPayments`).
- (c) Parcial — só algumas rotas (ex.: usuários + pedidos), pagamentos fora.

**Status:** Fechado como **(b)** — estende o gateway com as 3 rotas admin + RPCs novos. Motivo: admin gerencia tudo de verdade (usuários, pedidos, pagamentos), não só produtos. ADR-013.

---

## D-020 — Sessão/JWT da UI: refresh no gateway vs redirect no 401 (Fase 9)

**Contexto:** Access expira em 1h; refresh em 24h. O RPC `Refresh` existe no auth-service mas o gateway não expõe refresh na borda.

**Opções:**
- (a) Adicionar `POST /auth/refresh` ao gateway (chama o RPC `Refresh` existente); UI renova automaticamente antes de expirar.
- (b) Sem mudança no backend; UI redireciona ao login quando o access expira (401).

**Status:** Fechado como **(a)** — `/auth/refresh` no gateway + auto-refresh na UI (single-flight). Motivo: experiência de sessão contínua; a mudança é pequena (RPC já existe). ADR-013.

---

## D-021 — Runtime da UI (Fase 9)

**Contexto:** Como a UI será executada/implantada.

**Opções:**
- (a) Dev server (Vite) com proxy ao gateway — simples, só dev.
- (b) Container (nginx) + manifest k8s no cluster — produção-like, como as outras fases.
- (c) Ambos.

**Status:** Fechado como **(b)** — container nginx + `k8s/ui.yaml` no cluster kind; o dev server do Vite (proxy para 8088) permanece como ferramenta de desenvolvimento. Motivo: mesmo padrão das Fases 2–6 (deployável por serviço). ADR-014.

---

## D-022 — Browser E2E com Playwright (Fase 9) — reabre D-011

**Contexto:** D-011 escolheu API-only (sem browser) porque não havia UI. Com a UI da Fase 9, browser E2E passa a ser possível.

**Opções:**
- (a) Browser E2E (Playwright chromium) cobrindo login → fluxo cliente → admin; reabre D-011 com novo ADR.
- (b) Manter API-only; UI validada manualmente nesta fase; browser fica para fase futura.

**Status:** Fechado como **(a)** — browser E2E na suíte `e2e/` (reusa harness + seed). Motivo: a UI existe e merece cobertura de browser. ADR-015.

---

## D-023 — CI: `mvn test` não gera jar (Fase 9, correção de infra)

**Contexto:** O CI por serviço (`.github/workflows/ci-per-service.yml`) rodava `mvn -B -pl <servico> test` e depois `docker build` — mas o Dockerfile de cada serviço faz `COPY target/*.jar` e o jar só é gerado na fase `package`. Em checkout limpo do GitHub (sem jar prévio), o build da imagem falhava para os serviços Java alterados no PR. Isso ficou mascarado localmente porque builds manuais/`ci/pipeline.sh` deixavam jars antigos em `target/` (armadilha já registrada nas notas da task 01 da Fase 9).

**Opções:**
- (a) Trocar `test` → `package` no CI e no pipeline local (package roda os testes E gera o jar).
- (b) Manter `test` e adicionar um step `package` separado (dupla execução da compilação).
- (c) Mudar o Dockerfile para não depender do jar (multi-stage com `mvn package` dentro da imagem — pesado, muda o padrão das fases).

**Status:** Fechado como **(a)** — `mvn -B -pl <servico> package` no workflow + `ci/pipeline.sh`. Motivo: menor mudança, mantém o padrão dos Dockerfiles (`COPY target/*.jar`) e os testes continuam rodando (package executa a fase test). Validado localmente: `mvn test` dos 4 serviços passa (BUILD SUCCESS); `docker build` sem jar falha (confirmando a causa).

---

## D-024 — CI: GITHUB_TOKEN sem `packages: write` (Fase 9, correção de infra)

**Contexto:** No PR da Fase 9, o job `build-test-deploy` falhou no publish para o GHCR com `error from registry: installation not allowed to Create organization package`. Causa: o workflow `ci-per-service.yml` não declara `permissions:`, e o padrão do token `GITHUB_TOKEN` é somente leitura para packages — o primeiro push (que cria o pacote automaticamente) é negado. Não é preciso "registrar" a aplicação manualmente: o GHCR cria o pacote no primeiro push bem-sucedido.

**Opções:**
- (a) Declarar `permissions: {contents: read, packages: write}` no job do workflow.
- (b) Mudar o padrão de permissões do repo/org (Settings → Actions → General) para read/write.
- (c) Usar um PAT com `write:packages` em vez do `GITHUB_TOKEN`.

**Status:** Fechado como **(a)** — permissões explícitas no workflow (menor mudança, não depende de configuração manual do repo/org, e é o padrão recomendado pela documentação do GitHub). Motivo: o pacote é criado automaticamente no primeiro push com a permissão correta.

**Desfecho (validado no PR #1):** com `packages: write`, o gateway publishou com sucesso, mas auth/order/payment ainda falharam com `denied` — os 4 jobs da matrix criam os pacotes **em paralelo** e a criação simultânea correu (3 negações, 1 sucesso). Os pacotes (`estudo/auth|order|payment|gateway`) foram criados; ao **re-executar os jobs falhados** o push passou a ser *write* (pacote já existente) e os 4 jobs concluíram com **Success** (run #3, attempt #2). Lição: na primeira publicação de N pacotes distintos em paralelo, pode haver negação transitória de criação — re-executar resolve; depois são sempre writes.

---

## D-025 — Orquestração do checkout: docs dizem cart→order; realidade é gateway (Fase 10)

**Contexto:** A revisão do projeto (pós-Fase 9) apontou deriva entre `ARCHITECTURE.md`
§5.3 ("cart-service chama order-service via gRPC") e a implementação: o **gateway**
orquestra o checkout (`OrderAdapter.checkout`: GetCart → CreateOrder → ClearCart só se
CONFIRMED), e o RPC `Checkout` do cart-service é um **stub**
(`CartService.java:77-79` — "Stub até a task 02... o checkout será orquestrado pelo
order-service"). Na prática, a orquestração ficou no gateway (espelhando o monólito) e
a saga continua no order-service (ADR-006 intacta).

**Opções:**
- (a) Implementar o checkout no cart-service (cart chama order via gRPC) — fiel ao doc,
  mas mexe em superfície já testada (E2E) e amplia o escopo da Fase 9.
- (b) **Docs refletem a realidade** (gateway orquestra); o `Checkout` do cart permanece
  stub como superfície didática.

**Status:** Fechado como **(b)** — alinhamento documental (regra 5 do `AGENTS.md`), não
mudança de arquitetura. A saga pedido→pagamento continua no order-service (D-002/ADR-006
intactos). Refletido em `ARCHITECTURE.md` §5 (Fase 10 / Task 02). Reabrir só com novo ADR.

---

## D-026 — Convenção de registry: manifests `:local` vs `estudo-registry:5000` vs GHCR (Fase 10)

**Contexto:** Coexistem três convenções de imagem: (1) manifests k8s pinam
`estudo/<svc>:local` (baseline via `kind load`); (2) o pipeline local
(`ci/pipeline.sh`) publica em `estudo-registry:5000` e faz `kubectl set image`;
(3) o CI (GitHub) publica em `ghcr.io/<owner>/<repo>/<svc>:<sha>` (caminho
repo-scoped — o `GITHUB_TOKEN` só publica em pacotes vinculados ao repositório;
o caminho anterior `ghcr.io/<owner>/estudo/<svc>` era **negado** pelo registry
com "error from registry: denied" (run #5 do CI, PR #2) e foi corrigido em
seguida). A tag
`:local` fica em cache no node do kind e não é re-puxada (armadilha registrada nas
notas da Fase 9), e `kubectl apply -f k8s/<svc>.yaml` reverte o deploy para o
baseline `:local`.

**Opções:**
- (a) Unificar em **GHCR** (manifests + pipeline local apontam para ghcr.io) — um só
  registry, mas o kind precisa de egress + auth para puxar (pacotes GHCR default privados).
- (b) Unificar em **registry local** (`estudo-registry:5000`) — simples e sem auth, mas o
  CI (runner) não alcança o kind local; o publish GHCR vira só artefato.
- (c) **Manter os três** com papéis claros (manifests=baseline local, pipeline=dev,
  CI=artefato+deploy documentado) e documentar a armadilha do `:local`.

**Status:** **Resolvido** — opção **(c) manter os três papéis** (task 14 da Fase 11,
ADR-018). Papéis + armadilha do `:local` documentados em `README.md` (seção "Convenção de
registry e imagens") e no ADR-018. Não unificar nesta fase: unificar (a/b) exige decisão de
infra do kind (auth/egress para GHCR — pacotes GHCR default privados) e merece plano
próprio. Drift CI↔cluster registrado como conscious gap (o CI produz o artefato GHCR; o
kind local roda a imagem do registry local). Reabrir só com novo ADR.

---

## D-027 — Outbox da saga: `order.created` publicado antes do commit (Fase 10)

**Contexto:** `OrderService.create` é `@Transactional` e publica o evento `order.created`
(`eventPublisher.publishCreated`) **antes do commit** da transação DB. Sem outbox, um
rollback posterior pode gerar **evento fantasma** (evento publicado, pedido não
persistido) ou **evento perdido** (commit falhou após publicação). Além disso, a saga
(ReserveStock + Charge, 2–3s por chamada com retries) roda dentro da transação aberta.

**Opções:**
- (a) **Outbox pattern**: persistir eventos numa tabela `order_events` na mesma
  transação e um relay publica após o commit (atômico, padrão de mercado).
- (b) **Publicar pós-commit**: usar `TransactionSynchronization`/`@TransactionalEventListener`
  para publicar só no commit (mais simples, mas sem garantia de entrega se o processo
  morrer entre commit e publish).
- (c) **Aceitar como risco didático**: o estudo já compensa com idempotência
  (`order-<id>`) e E2E; documentar o risco e não mudar.

**Status:** **Resolvido (Fase 11 / task 03 — ADR-016).** Implementada a opção (b):
a persistência do PENDING e de cada transição de estado passaram a usar
`TransactionTemplate` (transação curta) e os eventos (`order.created/confirmed/cancelled`)
são publicados **depois do commit** — rollback não publica fantasma. A saga (`runSaga`)
roda fora da transação DB; o contrato da API permanece (o gateway espera o status final
da saga na resposta do `CreateOrder`). Mecanismo: `TransactionTemplate` + publicação
síncrona pós-commit (equivalente semântico a `@TransactionalEventListener(AFTER_COMMIT)`,
síncrono e sem broker de eventos internos). Teste unitário `OrderServicePostCommitTest`
verifica a ordenação (commit → publish) e o rollback sem publicação. A opção (a) outbox
(tabela `order_events` já existe) fica para uma fase futura de produção.

---

## D-028 — Retry em `DEADLINE_EXCEEDED` no `GrpcRetry` (Fase 11)

**Contexto:** a flakiness do E2E é mascarada com sleeps fixos (retry de checkout 3s×8/12)
e não corrigida na raiz: restarts do payment deixam o canal gRPC order→payment instável →
`DEADLINE_EXCEEDED waiting_for_connection` → o `GrpcRetry` (`order/.../grpc/GrpcRetry.java:19-21,41-51`)
**só retenta `UNAVAILABLE`** (decisão intencional, comentada) → a saga cancela → 500.
Cada tentativa falhada cria pedido CANCELLED (carrinho preservado).

**Opções:**
- (a) **Retry em `DEADLINE_EXCEEDED`** para operações idempotentes — `Charge` já é
  doubly-safe pela idempotency key (ADR-007/D-003); reabre a decisão comentada no código.
- (b) Manter só `UNAVAILABLE` e corrigir a flakiness via `expect.poll` + `retries: 1` no
  Playwright (sem mudar a semântica do retry).
- (c) Híbrido — retry em DEADLINE só para mutações idempotentes (Charge), não para leitura.

**Status:** **Resolvido** — opção (c) híbrida: `GrpcRetry.callIdempotent` retenta também
em `DEADLINE_EXCEEDED` para **Charge** (idempotente pela key `order-<id>`, doubly-safe —
ADR-007/D-003); as demais operações (ReserveStock/ReleaseStock/Refund, não idempotentes)
seguem com retry só em `UNAVAILABLE`. `OrderService.runSaga` usa `callIdempotent` só no
Charge. Ver **ADR-017**. No E2E: sleeps fixos → `expect.poll` + `retries: 1` (task 12).

---

## D-029 — Monólito no escopo do CI / `affected-services` (Fase 11)

**Contexto:** `ci/affected-services.sh:19` — `SERVICES=(auth catalog cart order payment
notification gateway ui)`; o **monólito está ausente**. Mudanças em código Java do
monólito não disparam nenhum job (só os protos duplicados disparam o dono). O monólito
também não tem testes.

**Opções:**
- (a) Adicionar o monólito à matrix/pipeline (escopo ativo — ele é superfície didática
  da "dor" registrada no D-008).
- (b) Tratar como **arquivado/referência** (registrar que não entra no CI; a extração
  das Fases 2–3 já o desmontou parcialmente).
- (c) Registrar sem decidir agora.

**Status:** **Resolvido** — opção **(b) arquivado/referência** (task 13 da Fase 11). O
monólito é a referência didática da "dor" (D-008) e fachada de transição (consumidor de
protos, coberto pelo `check-protos`); **não tem Dockerfile e não é implantado** (fora do
`SERVICES` do `ci/pipeline.sh` e do deploy). A extração das Fases 2–3 já o desmontou
parcialmente. Adicioná-lo à matrix exigiria special-casing (sem Dockerfile → sem
imagem/deploy) ou criar Dockerfile — escopo extra sem ganho proporcional (ele já tem um
teste, `ApiExceptionHandlerTest`, mas não é superfície ativa). **Decisão:** não entra na
matrix/pipeline; mudanças em `monolith/**` não disparam job de build/test (registrado aqui
e comentado em `ci/affected-services.sh`). Reabrir só com novo ADR.

---

## D-030 — E2E no CI (Fase 11)

**Contexto:** a suíte Playwright (`e2e/`, 8 specs api+ui) não roda em nenhum job do CI —
o único workflow (`ci-per-service.yml`) faz build+test Java e build da UI. O harness exige
cluster **kind** (manual: `e2e/harness/stack.sh`); um runner `ubuntu-latest` não alcança o
kind local (já registrado nas notas da task 01 da Fase 10).

**Opções:**
- (a) Job **noturno** com kind dentro do runner (cria cluster no runner, roda a suíte) —
  mais fiel, porém pesado (kind + port-forwards + cleanup no runner).
- (b) Manter **local-only** + documentar por quê não (custo do kind no runner).
- (c) Híbrido — subset que não exige kind (improvável: o gateway vive no cluster).

**Status:** **Resolvido** — opção **(b) local-only + documentar** (task 13 da Fase 11). O
harness exige um cluster **kind** (`e2e/harness/stack.sh` cria port-forwards + cleanup); um
runner `ubuntu-latest` não alcança o kind local e subir kind no runner seria pesado
(cluster + port-forwards + cleanup por run). **Decisão:** a suíte E2E (8 specs api+ui)
continua **local-only** via `e2e/harness/stack.sh` + `npx playwright test` (registrado nas
notas da task 01 da Fase 10 e no README). O CI cobre build+teste unitário por serviço; o
E2E ponta-a-ponta roda localmente antes do MR. Reabrir só com novo ADR (se o custo do kind
no runner cair, reavaliar opção (a) noturna).

---

## D-031 — NetworkPolicy / PDB / HPA no k8s (Fase 11)

**Contexto:** grep confirma ausências em `k8s/`: `replicas: 1` em tudo (24 ocorrências),
nenhum NetworkPolicy/PDB/HPA/Ingress; nenhum `securityContext` (runAsNonRoot); resources
só memória (sem CPU → QoS Burstable cego para eviction/scheduling).

**Opções:**
- (a) Implementar **CPU requests/limits** + `securityContext` + NetworkPolicy (isolar o
  namespace `estudo`) — produção-like mínimo.
- (b) Registrar como **conscious gap** (estudo não exige orquestração avançada — D-010
  já escolheu kind sem Helm).
- (c) HPA no catalog (critério "escalar só o catalog" do ROADMAP §7 verificado só local).

**Status:** **Resolvido** (Fase 11 / task 09). Decisão:
- **(a) implementado — CPU + securityContext:** requests/limits de CPU nos 8 deployments
  Java+UI (apps 250m/1000m, ui 50m/250m, infra mantem memoria so) + `securityContext`
  `runAsNonRoot`/`runAsUser`/`allowPrivilegeEscalation:false`/`capabilities:drop ALL` em
  todos os pods (Java UID 1000 verificado; nginx UID 101 com listen 8080 + pid /tmp +
  chown dos dirs de cache/log). `imagePullPolicy: Always` + imagem canonica do registry
  (interage com a armadilha do `:local` — ver D-026/task 14).
- **(b) conscious gap — NetworkPolicy:** o CNI do kind é `kindnet` (sem Calico/Cilium),
  que **não enforce NetworkPolicy** — um policy aqui seria no-op não verificável. O
  namespace `estudo` já é dedicado (monO tenant, todos os services confiam entre si).
  Reabrir só com um CNI policy-capable (multi-tenancy/ingress real).
- **(b) conscious gap — PDB:** `replicas: 1` em tudo → PDB é quase moot (minAvailable=1
  bloqueia drain do node; maxUnavailable não protege nada). Reabrir quando replicas>1.
- **(b) conscious gap — HPA:** exige metrics-server (não implantado; D-010 escolheu kind
  sem orquestração avançada). O critério "escalar só o catalog" do ROADMAP §7 já foi
  verificado via load test da Fase 5 (ScaleCheck/k6), não via HPA.

Reabrir só com novo ADR.

---

## D-032 — Tokens da UI em `localStorage` (XSS) + CSP (Fase 11)

**Contexto:** access **e refresh** em `localStorage` (`ui/src/api/client.ts:22-23,37-42`);
qualquer script injetado lê ambos. Não há CSP no `nginx.conf` nem no `index.html`.

**Opções:**
- (a) Registrar o trade-off + adicionar **CSP via nginx** (mínimo) + security headers.
- (b) Cookie **httpOnly** para o refresh (elimina leitura do refresh por XSS; o access
  continua em JS para o header Authorization).
- (c) Nada (aceitar o risco didático).

**Status:** **Resolvido** — opção (a) aplicada na Fase 11 / task 07: CSP via `nginx.conf`
(`default-src 'self'; script-src 'self'; style-src 'self'; img-src 'self' data:;
connect-src 'self'; frame-ancestors 'self'`) + security headers (X-Content-Type-Options
nosniff, X-Frame-Options SAMEORIGIN, Referrer-Policy) + `server_tokens off`. Os tokens
seguem em `localStorage` (risco XSS mantido — trade-off didático aceito, sem inline na
SPA); cookie httpOnly para o refresh (opção (b)) fica para uma fase futura. Reabrir só
com novo ADR.

---

## D-033 — Secrets plaintext no repo (Fase 11)

**Contexto:** secrets commitados em plaintext — `k8s/01-secret.yaml:10-15` (jwt-secret,
db-user/pass, rabbitmq-user/pass), `docker-compose.yml` (`estudo/estudo` em todos os
bancos/broker), Grafana `admin`/`admin` (`k8s/30-observabilidade.yaml:249-250`), defaults
nos `application.properties` de todos os serviços. É escolha didática consciente (ADRs),
mas o `jwt-secret` idêntico nos 7 serviços é o ponto frágil real.

**Opções:**
- (a) Manter como escolha didática + **documentar** (registrar aqui).
- (b) Overlays **SOPS/kustomize** para separar dev/prod (produção-like).
- (c) **Secret scan no CI** (gitleaks) ao menos para detectar vazamentos (task 13).

**Status:** **Aberto.** Tendência: (a)+(c) — registrar e adicionar gitleaks no CI; (b) fica
para produção. Reabrir só com novo ADR.

**Atualização (Fase 11 / task 08):** o "ponto frágil real" (jwt-secret idêntico nos 7
services + monolito hardcoded no código) foi mitigado — todos os services e o monolito
usam override por env (`${JWT_SECRET:...}` / `@Value("${jwt.secret:...}")`). Os demais
secrets plaintext (db-user/pass, rabbitmq, Grafana admin) seguem como escolha didática
documentada aqui; gitleaks no CI fica na task 13.

---

## D-034 — Imagem em cache no kind: tag mutável `:local` + `IfNotPresent` (descoberto na Fase 11)

**Contexto:** durante as deploys das tasks 03/04, `ci/pipeline.sh` reportou rollout
"success", mas os pods continuaram rodando jars **velhos** (datados de dias antes).
Causa: o deployment usa tag mutável (`estudo-registry:5000/estudo/<svc>:local`) com
`imagePullPolicy: IfNotPresent` — o containerd do nó kind mantém a tag em cache e o
kubelet reutiliza a imagem antiga mesmo após `docker push` de uma imagem nova com a
mesma tag. Afetou a validação das tasks 03 (order) e 04 (catalog): o E2E foi rodado
contra código antigo até limpar o cache.

**Opções:**
- (a) Aceitar como caveat de dev e **documentar** (registrar aqui).
- (b) Tag **imutável por build** (git sha/timestamp) no pipeline + manifests — o cache
  nunca serve imagem errada (padrão de mercado).
- (c) **Limpar o cache do nó antes do deploy** (`ctr -n k8s.io images rm` + `rollout
  restart`) — workaround imediato usado nas tasks 03/04.

**Status:** **Aberto.** Tendência: (c) como workaround local já aplicado + (b) na task 13
(higiene de CI); (a) fica documentado. Reabrir só com novo ADR.

---

## D-035 — Payment: FAILED é terminal (retry com a mesma key não re-cobra)

**Contexto:** Fase 11 / task 06. O payment-service é idempotente por `idempotency_key`
(D-003 opcao (a)): uma key existente devolve a cobrança anterior **qualquer status**.
A dúvida era se `FAILED` deve ser terminal (retry devolve o FAILED existente) ou se
deve re-cobrar. O retry da saga só retenta `UNAVAILABLE` (GrpcRetry — erros de
transporte); falhas de negócio (FAILED) não disparam retry hoje.

**Opções:**
- (a) **FAILED terminal:** retry com a mesma key devolve o FAILED existente, sem
  re-cobrar. Consistente com a saga (só retenta UNAVAILABLE) e com a semântica de
  idempotência do D-003 (a key pinuma uma única cobrança).
- (b) FAILED re-tentável: re-cobrar com a mesma key (poderia aprovar depois), mas a
  key deixa de pinumar uma cobrança única — quebra a idempotência do D-003.

**Status:** **Resolvido** — opção (a). Documentado no javadoc do `PaymentService.charge`.

---

## Questões abertas (sem opção definida)

- Como simular atraso/falha aleatórios no gateway de pagamento de forma **reproduzível** nos testes?
- Qual estratégia de rollback de Flyway ao **recolher tabelas do monólito** durante a extração (Fase 2/3)?
- Como verificar "nenhum serviço acessa banco do vizinho" de forma automatizada (rede isolada por compose? regra de firewall?)?