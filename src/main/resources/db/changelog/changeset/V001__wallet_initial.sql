CREATE TABLE IF NOT EXISTS wallets
(
    id         UUID           PRIMARY KEY DEFAULT uuid_generate_v4(),
    balance    NUMERIC(19, 2) NOT NULL,
    version    INT            NOT NULL,
    created_at TIMESTAMPTZ    NOT NULL,
    updated_at TIMESTAMPTZ    NOT NULL
);