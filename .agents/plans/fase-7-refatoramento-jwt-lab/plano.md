# Plano — Fase 7: Refatoramento do jwt-lab

**Fonte:** análise do módulo `jwt-lab` (criado na Fase 0 / Task 04, ADR-005)
**Posição na fila:** adicionado após a Fase 6 (último plano da fila)
**Duração estimada:** 1 dia
**Pré-requisitos:** Task 04 da Fase 0 concluída (módulo existente e funcional)

## Objetivo

Refatorar o `jwt-lab` priorizando **organização**, **legibilidade** e **performance**, preservando o comportamento demonstrado (emissão access/refresh, validação, propagação em metadata, expiração e adulteração). O código reorganizado deve servir de semente para o `auth-service` (Fase 2) e para a validação no gateway (Fase 4).

## Diagnóstico (o que está desorganizado)

O módulo tem apenas 2 classes num pacote único (`com.estudo.jwtrlab`):

- `JwtLabMain` (92 linhas): os 5 cenários inline num único `main()`, com `System.out.println` repetitivo, cheques manuais (`"FALHA: ..."`), `Thread.sleep(2000)` e valores mágicos (prefixo `Bearer `, índice 5 no tamper, usuário/senha de exemplo).
- `TokenService` (70 linhas): utilitário 100% estático, configuração hardcoded (SECRET, ISSUER, TTLs) e `validate()` reconstruindo o parser (`Jwts.parser().verifyWith(KEY).build()`) a cada chamada.
- Pacote único e flat: código reutilizável (tokens) misturado com o demo (cenários).

Prioridades desta fase (nesta ordem):

1. **Organização** — separar o código reutilizável (token) do demo (cenários); configuração num lugar só.
2. **Legibilidade** — cenários nomeados e reutilizáveis; assertions em vez de prints manuais; sem valores mágicos.
3. **Performance** — parser de validação cacheado (thread-safe); expiração determinística sem sleep.

## Entregáveis

- Estrutura de pacotes: `token/` (TokenService + configuração) e `scenarios/` (demo).
- `JwtLabConfig`: fonte única de secret/issuer/TTLs (prepara a extração para o auth-service na Fase 2).
- Cenários extraídos em métodos nomeados que retornam resultado, com verificação automática e exit code no runner.
- `validate()` com parser cacheado; cenário de expiração sem `Thread.sleep` longo.
- Testes JUnit cobrindo os 5 cenários (verificação automática do comportamento preservado).

## Tasks

| # | Task | Depende de | Status |
|---|---|---|---|
| 01 | [Organização do módulo](tasks/01-organizacao-modulo.md) | — | concluída |
| 02 | [Legibilidade: cenários e assertions](tasks/02-legibilidade-cenarios.md) | 01 | concluída |
| 03 | [Performance: parser cacheado e expiração determinística](tasks/03-performance-validacao.md) | 01 | concluída |
| 04 | [Testes JUnit dos cenários](tasks/04-testes-junit.md) | 02, 03 | concluída |

## Critérios de sucesso da fase

- [x] `mvn -q -pl jwt-lab test` compila e roda os testes JUnit; todos passam.
- [x] O demo (`JwtLabMain`) continua executando os 5 cenários com o mesmo resultado final (RESUMO OK).
- [x] Pacote único organizado: token (reutilizável) separado dos cenários (demo); configuração num lugar só.
- [x] Sem valores mágicos no código (constantes nomeadas).
- [x] `validate()` usa parser cacheado; cenário de expiração não depende de sleep ≥ 2s.

## Referências

- `.agents/docs/decisoes-tecnicas.md` — ADR-005 (JWT validado no gateway + propagação em metadata).
- `.agents/plans/fase-0-fundacoes/tasks/04-lab-jwt.md` — origem do módulo e comportamento esperado.
- `.agents/docs/discussoes.md` — D-007 (abordagem do refatoramento: API estática vs componente instanciado).