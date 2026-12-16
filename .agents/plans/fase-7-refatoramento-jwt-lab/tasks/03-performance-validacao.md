# Task 03 — Performance: parser cacheado e expiração determinística

**Plano:** `.agents/plans/fase-7-refatoramento-jwt-lab/plano.md`
**Status:** concluída
**Dependências:** 01

## Objetivo

Remover os dois custos desnecessários do lab: a reconstrução do parser de validação a cada chamada e o `Thread.sleep(2000)` do cenário de expiração.

## Passos

1. Em `TokenService` (agora em `com.estudo.jwtrlab.token`), cacheiar o parser: `private static final JwtParser PARSER = Jwts.parser().verifyWith(KEY).build();` e usar `PARSER.parseSignedClaims(token)` no `validate()`. O parser do jjwt é imutável e thread-safe — pré-requisito para reuso sob concorrência no auth-service (Fase 2) e no gateway (Fase 4).
2. Tornar o cenário de expiração determinístico: emitir token com TTL já vencido no instante da validação (ex.: TTL ≤ 0) e validar imediatamente, sem `Thread.sleep`.
3. Rodar o demo (Task 02): expiração continua rejeitada (`ExpiredJwtException`), demais cenários inalterados.
4. (Opcional) Medir o tempo de execução do demo antes/depois e registrar nas Notas.

## Critérios de aceitação

- [x] `validate()` usa um parser estático cacheado (sem rebuild por chamada).
- [x] O cenário de expiração não depende de sleep ≥ 2s e continua rejeitando o token vencido.
- [x] Os demais cenários produzem o mesmo resultado.

## Notas

- jjwt 0.12: `Jwts.parser().verifyWith(KEY).build()` produz `JwtParser` reutilizável e thread-safe; `KEY` já é computado uma única vez (`static final`) — manter.
- BCrypt com strength default (10) é suficiente para o lab; não otimizar.
- A troca para TTL vencido muda só o mecanismo do cenário (expiração real, sem espera); a demonstração didática continua válida.

### Evidências

- `TokenService` (token/): `private static final JwtParser PARSER = Jwts.parser().verifyWith(KEY).build()` (computado 1x, imutável/thread-safe); `validate()` agora usa `PARSER.parseSignedClaims(token).getPayload()` — sem rebuild por chamada. Prepara reuso sob concorrência (auth-service Fase 2 / gateway Fase 4).
- `LabScenarios.tokenExpirado()`: `EXPIRED_TTL_SECONDS = -1` (TTL ≤ 0 → já vencido no instante da validação); removido o `Thread.sleep(2000)` (`aguardarExpiracao()` e `EXPIRATION_WAIT_MS` eliminados). Validação imediata → `ExpiredJwtException`.
- `mvn -q -pl jwt-lab compile` exit=0; demo: expiração continua rejeitada (`ExpiredJwtException`), demais cenários inalterados (RESUMO OK), exit 0.
- **Medição (passo 4, opcional):** antes havia `sleep(2000)` no cenário de expiração (demo ≈ 2,5s); depois o demo roda em **~547 ms** — o sleep de 2s foi eliminado.