-- Extração do catálogo (Fase 2 / Task 02): tabelas products, categories e stock
-- saem do schema do monólito. cart_items/order_items guardam snapshot de
-- nome/preço; a FK de cart_items para products é cortada (product_id vira
-- coluna simples; identidade do produto vem do catalog-service via gRPC).
ALTER TABLE cart_items DROP CONSTRAINT IF EXISTS cart_items_product_id_fkey;
DROP TABLE IF EXISTS stock;
DROP TABLE IF EXISTS products;
DROP TABLE IF EXISTS categories;