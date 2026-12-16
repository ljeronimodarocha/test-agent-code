# Task 01 — App monolítico

**Plano:** `.agents/plans/fase-1-monolito/plano.md`
**Status:** concluída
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

- [x] Um único processo atende todos os fluxos.
- [x] Fluxo registrar → carrinho → checkout → pagamento → notificação funciona.
- [x] Notificação aparece em log/console ao confirmar pedido.

## Notas

Este app é "descartável" — será desmontado na Fase 2/3. O objetivo é sentir a dor, não polir.

**Execução (concluída):**
- Módulo `monolith` (spring-boot-starter-web + jjwt 0.12.6), adicionado ao POM raiz.
- Persistência **em memória** (ConcurrentHashMap) nesta task; banco real entra na task 02.
- Fluxos centralizados: `AuthService` (registro/login, JWT HS256 + SHA-256), `CatalogService` (CRUD), `CartService` (carrinho por usuário), `OrderService` (checkout: cria pedido → `PaymentService` simulado → notificação → CONFIRMED), `NotificationService` (console).
- `AuthFilter` valida Bearer token em `/cart/**` e `/orders/**` (401 sem token).
- REST: `/auth/register`, `/auth/login`, `/products` (GET/POST/DELETE), `/cart` (GET/POST items/DELETE), `/orders/checkout` + `/orders`.
- Demo validada (porta 8085, 8080 ocupada por outro processo no host): register → login → produto → carrinho (401 sem token) → checkout `CONFIRMED` total 399.80 → `[notification] pedido confirmado` no log → listagem de pedidos.