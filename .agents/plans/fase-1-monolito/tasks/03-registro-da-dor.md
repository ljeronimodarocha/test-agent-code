# Task 03 — Registro da dor

**Plano:** `.agents/plans/fase-1-monolito/plano.md`
**Status:** concluída
**Dependências:** 01, 02

## Objetivo

Documentar as dores sentidas no monólito, para embasar a extração gradual da Fase 2.

## Passos

1. Observar e registrar exemplos concretos das dores do §1 do plano mestre:
   - deploy único (mudança pequena → redesployar tudo);
   - schema gigante compartilhado (acoplamento de dados);
   - escala acoplada (picos de catálogo → escalar o app inteiro);
   - falta de isolamento de falhas (um bug derruba o fluxo);
   - times bloqueados (um repo/schema → conflitos e fila de merge).
2. Registrar o documento de dor como uma nova entrada em `.agents/docs/discussoes.md` (ex.: "D-00x — Registro da dor do monólito"), ou como apêndice ligado a D-001.
3. Ligar cada dor ao serviço que a resolverá na extração.

## Critérios de aceitação

- [x] Entrada de dor escrita em `.agents/docs/discussoes.md` com exemplos concretos.
- [x] Cada dor mapeada ao serviço/microsserviço que a resolve.

## Notas

Saída desta task vira insumo da Fase 2 (extração gradual). Manter como evidência da "dor visceral".

**Execução (concluída):**
- Entrada **D-008 — Registro da dor do monólito** escrita em `.agents/docs/discussoes.md` (formato contexto → opções → status), com exemplos concretos observados na Fase 1 (deploy único na task 02, FKs cross-domínio no schema de 11 tabelas, `Thread.sleep` no checkout transacional, colisão na migration/POM compartilhado).
- Cada dor mapeada ao serviço/decisão que a resolve: deploy por serviço (Fases 2–6), Postgres por serviço (ADR-004), catalog escala sozinho, gRPC+saga com compensação (D-002), mono-repo módulo por serviço (ADR-008).