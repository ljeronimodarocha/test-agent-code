# Task 02 — Legibilidade: cenários nomeados e assertions

**Plano:** `.agents/plans/fase-7-refatoramento-jwt-lab/plano.md`
**Status:** concluída
**Dependências:** 01

## Objetivo

Dividir o `main()` monolítico em cenários nomeados e reutilizáveis, trocar os cheques manuais (`"FALHA: ..."`) por verificações automáticas e eliminar valores mágicos.

## Passos

1. Criar `com.estudo.jwtrlab.scenarios.LabScenarios` com um método por cenário, cada um retornando um resultado (ex.: `record ScenarioResult(String nome, boolean passou, String detalhe)`):
   - `loginBcrypt()` — encode + matches da senha de exemplo;
   - `emissaoAccessRefresh()` — emite access/refresh, valida e retorna os claims observados;
   - `propagacaoMetadata()` — grava o token em metadata `authorization: Bearer <token>` e valida "fora do emissor";
   - `tokenExpirado()` — emite com TTL já vencido e confirma a rejeição;
   - `assinaturaAdulterada()` — adultera o payload e confirma a rejeição.
2. Centralizar a verificação de rejeição num helper (ex.: `expectRejected(Supplier)` que captura `JwtException` e devolve `passou`) — sem `System.out.println("FALHA: ...")` espalhado pelo código.
3. Extrair valores mágicos para constantes nomeadas: prefixo `Bearer `, índice do caractere adulterado no payload e dados de exemplo (usuário/senha).
4. Reescrever `JwtLabMain` como runner fino: executa os 5 cenários, imprime os resultados e o RESUMO, e sai com exit code ≠ 0 se algum cenário falhar.
5. Rodar o demo e comparar com a saída anterior (mesmos 5 cenários, RESUMO OK, exit code 0).

## Critérios de aceitação

- [x] Nenhum cenário inline no `main()`; cada cenário é um método nomeado em `LabScenarios` que retorna resultado (sem println acoplado à verificação).
- [x] Rejeições verificadas por assertions/helpers; falha de qualquer cenário resulta em exit code ≠ 0.
- [x] Sem valores mágicos: `Bearer`, índice do tamper e dados de exemplo são constantes.
- [x] Demo roda com o mesmo resultado (RESUMO OK).

## Notas

- O valor didático do lab é imprimir os cenários (claims, tokens truncados): os prints ficam no runner, a lógica de verificação fica nos cenários — isso permite a Task 04 reutilizar os mesmos métodos em testes JUnit.
- `record ScenarioResult` (Java 21) mantém o retorno pequeno e legível.

### Evidências

- `jwt-lab/src/main/java/com/estudo/jwtrlab/scenarios/LabScenarios.java` (novo): `record ScenarioResult(String nome, boolean passou, String detalhe)` + 5 métodos nomeados — `loginBcrypt()`, `emissaoAccessRefresh()`, `propagacaoMetadata()`, `tokenExpirado()`, `assinaturaAdulterada()` — cada um retorna `ScenarioResult` (sem println acoplado à verificação).
- Helper `expectRejected(String nome, Supplier<Claims>)` centraliza a verificação de rejeição (captura `JwtException`, `passou=true` se rejeitado) — sem `"FALHA: ..."` espalhado.
- Valores mágicos → constantes: `EXAMPLE_USER="user-estudo"`, `EXAMPLE_PASSWORD="segredo-lab"`, `BEARER_PREFIX="Bearer "`, `TAMPER_INDEX=5`, `EXPIRED_TTL_SECONDS=1`, `EXPIRATION_WAIT_MS=2000`, `TRUNCATE_LENGTH=40`.
- `JwtLabMain.java` reescrito como runner fino: executa os 5 cenários, imprime resultados + RESUMO, `System.exit(1)` se algum cenário falhar (`todosOk = allMatch(passou)`).
- `mvn -q -pl jwt-lab compile` exit=0; demo: mesmos 5 cenários (login confere, emissão access/refresh com claims sub/roles/type, propagação metadata validada fora do emissor, expiração rejeitada `ExpiredJwtException`, assinatura adulterada rejeitada `SignatureException`) + RESUMO OK, **exit code 0**.
- Observação: o mecanismo do expirado (TTL=1 + sleep 2s) é preservado aqui (fidelidade de comportamento); a Task 03 o torna determinístico (TTL ≤ 0, sem sleep).