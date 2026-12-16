# Task 02 — Schema com Flyway

**Plano:** `.agents/plans/fase-1-monolito/plano.md`
**Status:** pendente
**Dependências:** 01

## Objetivo

Criar o schema **único e compartilhado** do monólito com Flyway, cobrindo todas as tabelas do domínio.

## Passos

1. Configurar Spring Data JPA + Flyway no módulo `monolith` apontando para o Postgres de referência.
2. Escrever a migration inicial com as tabelas: `users`, `products`, `categories`, `stock`, `carts`, `cart_items`, `orders`, `order_items`, `order_events`, `payments`, `notifications`.
3. Rodar a migration e validar que o schema cria corretamente.
4. Ligar as entidades JPA às tabelas.

## Critérios de aceitação

- [ ] Flyway cria todas as tabelas do domínio num único banco.
- [ ] App monolítico lê/escreve nessas tabelas.

## Notas

Este schema gigante é o "alvo" da extração: na Fase 2/3 cada serviço leva as suas tabelas e remove as do vizinho.