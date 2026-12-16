# Task 04 — Testes JUnit dos cenários

**Plano:** `.agents/plans/fase-7-refatoramento-jwt-lab/plano.md`
**Status:** pendente
**Dependências:** 02, 03

## Objetivo

Dar verificação automática ao comportamento do lab: cada cenário vira um teste JUnit com assertions, preservando o demo executável.

## Passos

1. Adicionar ao `jwt-lab/pom.xml` a dependência `org.junit.jupiter:junit-jupiter` com escopo `test` (sem versão — gerenciada pelo spring-boot-starter-parent do POM raiz).
2. Criar `src/test/java/com/estudo/jwtrlab/scenarios/LabScenariosTest` cobrindo os 5 cenários:
   - bcrypt confere a senha de exemplo;
   - emissão/validação de access e refresh com claims corretos (`sub`, `roles`, `type`);
   - propagação via metadata (`authorization: Bearer <token>`) validada fora do emissor;
   - token expirado rejeitado;
   - payload adulterado rejeitado.
3. Reutilizar os métodos da Task 02 (`LabScenarios`) em vez de duplicar a lógica dos cenários.
4. Rodar `mvn -q -pl jwt-lab test` (todos verdes) e rodar o demo (RESUMO OK).

## Critérios de aceitação

- [ ] Testes JUnit cobrindo os 5 cenários, todos passando em `mvn -q -pl jwt-lab test`.
- [ ] Sem duplicação: os testes reutilizam os cenários da Task 02.
- [ ] Demo continua rodando com o mesmo resultado.

## Notas

- O POM raiz herda `spring-boot-starter-parent` (3.3.5): versão do junit-jupiter e do surefire já são gerenciadas — não fixar versão no módulo.
- Testar comportamento (rejeição com `JwtException`, claims esperados), não detalhes de implementação (ex.: índice do tamper).
- O demo (`JwtLabMain`) continua existindo como runner didático; os testes são a fonte da verdade da verificação.