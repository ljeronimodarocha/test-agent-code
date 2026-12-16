-- Extração do pagamento (Fase 3 / Task 03): tabela payments sai do schema do
-- monólito. pagamentos passam a viver no payment-service (banco próprio).
-- notifications fica até a task 05.
DROP TABLE IF EXISTS payments;