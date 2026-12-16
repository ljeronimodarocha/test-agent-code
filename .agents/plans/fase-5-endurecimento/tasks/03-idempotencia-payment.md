# Task 03 — Idempotência no payment

**Plano:** `.agents/plans/fase-5-endurecimento/plano.md`
**Status:** pendente
**Dependências:** 02

## Objetivo

Verificar de ponta a ponta que o retry de `Charge` com a mesma idempotency key não duplica a cobrança.

## Passos

1. Confirmar a estratégia de idempotência (ver D-003): unicidade no banco (`payments.idempotency_key` UNIQUE).
2. Implementar/validar a deduplicação no `payment-service`: mesma key → mesma cobrança (retorna o resultado anterior).
3. Testar: enviar `Charge` duas vezes com a mesma key e mesmo payload → um único registro em `payments`.
4. Testar keys diferentes → cobranças distintas.

## Critérios de aceitação

- [ ] Retry com a mesma idempotency key não cria cobrança duplicada.
- [ ] Keys distintas geram cobranças distintas.
- [ ] Unicidade garantida no banco (constraint UNIQUE).

## Notas

ADR-007 e D-003. Decidir a estratégia (banco vs Redis) antes de implementar.