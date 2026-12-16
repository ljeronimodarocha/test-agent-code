-- Banco proprio do notification-service (ADR-004/009 + D-005 opcao (b)).
-- Tabela: notifications (historico consultavel via ListNotifications).
CREATE TABLE notifications (
    id         BIGSERIAL PRIMARY KEY,
    event_type VARCHAR(40)  NOT NULL,
    payload    TEXT         NOT NULL,
    status     VARCHAR(20)  NOT NULL,
    sent_at    TIMESTAMP    NOT NULL DEFAULT now()
);