CREATE TABLE IF NOT EXISTS wallet_transactions (
    transaction_id UUID            PRIMARY KEY,
    wallet_id      UUID            NOT NULL,
    operation_type VARCHAR(32)     NOT NULL,
    amount         NUMERIC(19, 2)  NOT NULL,
    status         VARCHAR(32)     NOT NULL,
    created_at     TIMESTAMPTZ     NOT NULL,

    CONSTRAINT fk_wallet
        FOREIGN KEY(wallet_id)
        REFERENCES wallets(id)
);

CREATE INDEX idx_wallet_transactions_on_wallet_id ON wallet_transactions(wallet_id);