-- Banco proprio do payment-service (ADR-004/007). Tabela: payments.
-- idempotency_key UNIQUE = opcao (a) de D-003 (retry nao duplica cobranca).
CREATE TABLE payments (
    id               BIGSERIAL PRIMARY KEY,
    order_id         BIGINT        NOT NULL,
    amount           NUMERIC(12,2) NOT NULL,
    status           VARCHAR(20)   NOT NULL,
    idempotency_key  VARCHAR(100)  NOT NULL UNIQUE
);