# Task 01 — App monolítico

**Plano:** `.agents/plans/fase-1-monolito/plano.md`
**Status:** pendente
**Dependências:** Fase 0 (mono-repo)

## Objetivo

Criar um único app Spring Boot que implementa todos os fluxos do e-commerce de forma centralizada.

## Passos

1. Criar o módulo `monolith` no mono-repo (Spring Boot 3, Java 21).
2. Implementar os fluxos de forma centralizada:
   - auth: registro/login (JWT simples, sem gateway).
   - catalog: CRUD de produtos + listagem.
   - cart: carrinho por usuário.
   - order: criar pedido + estados.
   - payment: cobrança simulada.
   - notification: log/console ao confirmar pedido.
3. Expor via REST (sem gRPC nesta fase — é o monólito).
4. Subir o app e verificar o fluxo completo ponta a ponta.

## Critérios de aceitação

- [ ] Um único processo atende todos os fluxos.
- [ ] Fluxo registrar → carrinho → checkout → pagamento → notificação funciona.
- [ ] Notificação aparece em log/console ao confirmar pedido.

## Notas

Este app é "descartável" — será desmontado na Fase 2/3. O objetivo é sentir a dor, não polir.