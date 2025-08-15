CREATE TABLE IF NOT EXISTS wallets
(
    id         UUID           PRIMARY KEY,
    balance    NUMERIC(19, 2) NOT NULL DEFAULT 0.00,
    version    INT            NOT NULL,
    created_at TIMESTAMPTZ    NOT NULL,
    updated_at TIMESTAMPTZ    NOT NULL
);