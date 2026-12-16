# Task 01 — Setup do mono-repo

**Plano:** `.agents/plans/fase-0-fundacoes/plano.md`
**Status:** concluída
**Dependências:** —

## Objetivo

Criar a estrutura base do mono-repo com um módulo por serviço (build unificado), conforme ADR-008.

## Passos

1. Inicializar git no diretório do projeto.
2. Escolher e configurar o build (Maven ou Gradle) com um POM/`settings` raiz e um módulo por serviço: `auth`, `catalog`, `cart`, `order`, `payment`, `notification`, `gateway`.
3. Definir Java 21 e Spring Boot 3 como versões padrão (propriedades no build raiz).
4. Criar `.gitignore` (build, IDE, env) e um `README.md` apontando para `AGENTS.md`.
5. Validar que o build raiz compila (mesmo com módulos vazios/esqueleto).

## Critérios de aceitação

- [x] Estrutura de pastas/módulos por serviço criada.
- [x] Build raiz compila com Java 21 / Spring Boot 3 configurados.
- [x] Git inicializado com `.gitignore`.

## Notas

ADR-008 (mono-repo inicial). Build tool decidido: **Maven** (registrado em `.agents/docs/discussoes.md` D-006).

**Execução (concluída):**
- JDK 21 (Temurin 21.0.13.1) + Maven 3.9.16 instalados em `.tools/` (gitignored); ambiente via `source .tools/env.sh`.
- Mono-repo Maven criado: POM raiz (`spring-boot-starter-parent` 3.3.5, Java 21) + 7 módulos (`auth`, `catalog`, `cart`, `order`, `payment`, `notification`, `gateway`), cada um com app Spring Boot mínima.
- `mvn -B compile` → **BUILD SUCCESS** (root + 7 módulos).
- Git inicializado + `.gitignore` (ignora `.tools/` e `target/`) + commit inicial.
- `README.md` na raiz aponta para `AGENTS.md`.