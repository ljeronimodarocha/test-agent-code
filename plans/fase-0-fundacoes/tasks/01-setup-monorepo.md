# Task 01 — Setup do mono-repo

**Plano:** `plans/fase-0-fundacoes/plano.md`
**Status:** em-andamento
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

- [ ] Estrutura de pastas/módulos por serviço criada.
- [ ] Build raiz compila com Java 21 / Spring Boot 3 configurados.
- [ ] Git inicializado com `.gitignore`.

## Notas

ADR-008 (mono-repo inicial). Decidir Maven vs Gradle e registrar em `docs/discussoes.md` se houver dúvida.