-- Extração do pedido (Fase 3 / Task 02): tabelas orders, order_items e
-- order_events saem do schema do monólito. pedidos passam a viver no
-- order-service (banco proprio). payments/notifications ficam ate tasks 03/05;
-- as FKs para orders sao cortadas (order_id vira coluna simples).
ALTER TABLE payments DROP CONSTRAINT IF EXISTS payments_order_id_fkey;
ALTER TABLE notifications DROP CONSTRAINT IF EXISTS notifications_order_id_fkey;
DROP TABLE IF EXISTS order_items;
DROP TABLE IF EXISTS order_events;
DROP TABLE IF EXISTS orders;