-- Extração do auth (Fase 2 / Task 01): a tabela users sai do schema do monólito.
-- Corta as FKs cross-domínio (carts/orders passam a guardar user_id como coluna simples;
-- a identidade do usuário vem do JWT emitido pelo auth-service).
ALTER TABLE carts DROP CONSTRAINT IF EXISTS carts_user_id_fkey;
ALTER TABLE orders DROP CONSTRAINT IF EXISTS orders_user_id_fkey;
DROP TABLE IF EXISTS users;