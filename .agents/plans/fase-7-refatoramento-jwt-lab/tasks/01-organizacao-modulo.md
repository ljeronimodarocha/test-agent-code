# Task 01 — Organização do módulo: pacotes e configuração

**Plano:** `.agents/plans/fase-7-refatoramento-jwt-lab/plano.md`
**Status:** pendente
**Dependências:** —

## Objetivo

Separar o código reutilizável (emissão/validação de tokens) do demo (cenários) e centralizar a configuração do JWT num único lugar, sem alterar o comportamento demonstrado.

## Passos

1. Criar o subpacote `com.estudo.jwtrlab.token` e mover `TokenService.java` para lá (atualizando `package` e imports).
2. Criar `com.estudo.jwtrlab.token.JwtLabConfig` — classe final com construtor privado — contendo as constantes hoje hardcoded em `TokenService`: `SECRET`, `ISSUER`, `ACCESS_TTL_SECONDS`, `REFRESH_TTL_SECONDS`. Javadoc indicando que, na Fase 2, este ponto vira a configuração do auth-service.
3. Fazer `TokenService` ler esses valores de `JwtLabConfig` (mantendo a API pública estática atual — ver D-007).
4. Criar o subpacote `com.estudo.jwtrlab.scenarios` (a Task 02 move a lógica dos cenários para lá).
5. Compilar (`mvn -q -pl jwt-lab compile`) e executar o `JwtLabMain` com o classpath do módulo — confirmar que os 5 cenários e o RESUMO saem iguais aos de antes.

## Critérios de aceitação

- [ ] `TokenService` e `JwtLabConfig` em `com.estudo.jwtrlab.token`; subpacote `scenarios` criado.
- [ ] SECRET/ISSUER/TTLs definidos num único lugar (`JwtLabConfig`), sem duplicação no `TokenService`.
- [ ] Compila sem erros e o demo produz o mesmo resultado (5 cenários + RESUMO OK).

## Notas

- Não renomear classes nem alterar os claims (`sub`, `roles`, `type`, `exp`, `iat`, `iss`, `jti`) — o contrato é o do ADR-005.
- Manter a API estática do `TokenService` por ora (D-007); a decisão de instanciar acontece na Fase 2 (extração do auth-service).
- A chave HMAC continua computada uma única vez (`static final`) — manter.