# Task 02 — Legibilidade: cenários nomeados e assertions

**Plano:** `.agents/plans/fase-7-refatoramento-jwt-lab/plano.md`
**Status:** pendente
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

- [ ] Nenhum cenário inline no `main()`; cada cenário é um método nomeado em `LabScenarios` que retorna resultado (sem println acoplado à verificação).
- [ ] Rejeições verificadas por assertions/helpers; falha de qualquer cenário resulta em exit code ≠ 0.
- [ ] Sem valores mágicos: `Bearer`, índice do tamper e dados de exemplo são constantes.
- [ ] Demo roda com o mesmo resultado (RESUMO OK).

## Notas

- O valor didático do lab é imprimir os cenários (claims, tokens truncados): os prints ficam no runner, a lógica de verificação fica nos cenários — isso permite a Task 04 reutilizar os mesmos métodos em testes JUnit.
- `record ScenarioResult` (Java 21) mantém o retorno pequeno e legível.