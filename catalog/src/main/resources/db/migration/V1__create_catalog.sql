-- Banco proprio do catalog-service (ADR-004).
-- Tabelas: categories, products, stock (extraidas do schema do monolito).

CREATE TABLE categories (
    id   BIGSERIAL PRIMARY KEY,
    name VARCHAR(120) NOT NULL UNIQUE
);

CREATE TABLE products (
    id          BIGSERIAL PRIMARY KEY,
    name        VARCHAR(200)  NOT NULL,
    description TEXT,
    price       NUMERIC(12,2) NOT NULL,
    category_id BIGINT        NOT NULL REFERENCES categories (id)
);

CREATE TABLE stock (
    id         BIGSERIAL PRIMARY KEY,
    product_id BIGINT NOT NULL UNIQUE REFERENCES products (id),
    quantity   INT    NOT NULL DEFAULT 0
);