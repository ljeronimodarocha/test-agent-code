-- Banco proprio do cart-service (ADR-004). Tabelas: carts + cart_items.
CREATE TABLE carts (
    id         BIGSERIAL PRIMARY KEY,
    user_id    BIGINT NOT NULL UNIQUE,
    updated_at TIMESTAMP NOT NULL DEFAULT now()
);

CREATE TABLE cart_items (
    id         BIGSERIAL PRIMARY KEY,
    cart_id    BIGINT NOT NULL REFERENCES carts (id) ON DELETE CASCADE,
    product_id BIGINT NOT NULL,
    name       VARCHAR(200)   NOT NULL,
    quantity   INT            NOT NULL,
    unit_price NUMERIC(12,2)  NOT NULL
);