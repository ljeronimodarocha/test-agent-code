# Microserviços — E-commerce (estudo)

Mono-repo de estudo em **Java 21 + Spring Boot 3**, com comunicação síncrona via **gRPC** e eventos via **RabbitMQ**.

**Comece aqui:** [`AGENTS.md`](AGENTS.md) — guia do projeto, mapa da informação e regras de trabalho.

| Arquivo | Conteúdo |
|---|---|
| [`ROADMAP.md`](ROADMAP.md) | Plano mestre (fonte da verdade das decisões) |
| [`ARCHITECTURE.md`](ARCHITECTURE.md) | Arquitetura-alvo (serviços, comunicação, infra) |
| [`.agents/docs/`](.agents/docs/) | Documentação, discussões e decisões técnicas (ADRs) |
| [`.agents/plans/`](.agents/plans/) | Planos por fase, cada um com pasta `tasks/` |

## Build

Requer **JDK 21 + Maven**. As ferramentas ficam em `.tools/` (gitignored):

```bash
source .tools/env.sh   # define JAVA_HOME e PATH para o JDK/Maven locais
mvn -q compile         # compila o mono-repo (todos os módulos)
```

## Serviços (módulos)

`auth`, `catalog`, `cart`, `order`, `payment`, `notification`, `gateway` — cada um é um módulo Maven independente (ver `ARCHITECTURE.md`).