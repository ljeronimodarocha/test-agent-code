-- Extração do carrinho (Fase 3 / Task 01): tabelas carts e cart_items saem do
-- schema do monólito. carrinho passa a viver no cart-service (banco proprio).
DROP TABLE IF EXISTS cart_items;
DROP TABLE IF EXISTS carts;