-- Fase 11 / task 04: invariantes de estoque/precificacao.
-- Estoque nunca negativo (defesa em profundidade alem do UPDATE atomico do
-- StockRepository.decrement WHERE quantity >= :quantity).
ALTER TABLE stock ADD CONSTRAINT stock_quantity_check CHECK (quantity >= 0);

-- Preco nao negativo (validacao de entrada no service + invariante no banco).
ALTER TABLE products ADD CONSTRAINT products_price_check CHECK (price >= 0);