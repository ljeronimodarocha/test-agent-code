-- Banco proprio do order-service (ADR-004). Tabelas: orders + order_items + order_events.
CREATE TABLE orders (
    id         BIGSERIAL PRIMARY KEY,
    user_id    BIGINT      NOT NULL,
    status     VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    created_at TIMESTAMP   NOT NULL DEFAULT now()
);

CREATE TABLE order_items (
    id         BIGSERIAL PRIMARY KEY,
    order_id   BIGINT      NOT NULL REFERENCES orders (id) ON DELETE CASCADE,
    product_id BIGINT      NOT NULL,
    name       VARCHAR(200) NOT NULL,
    quantity   INT          NOT NULL,
    unit_price NUMERIC(12,2) NOT NULL
);

-- Historico de transicoes da maquina de estados (auditavel).
CREATE TABLE order_events (
    id         BIGSERIAL PRIMARY KEY,
    order_id   BIGINT      NOT NULL REFERENCES orders (id) ON DELETE CASCADE,
    event      VARCHAR(20) NOT NULL,
    created_at TIMESTAMP   NOT NULL DEFAULT now()
);