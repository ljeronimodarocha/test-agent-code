-- Task 05: extrai a tabela notifications para o notification-service (banco
-- proprio, porta 5438). Os dados legados foram migrados para
-- notification_db.notifications antes desta migration (event_type=
-- 'order.confirmed', status=SENT).
DROP TABLE IF EXISTS notifications;