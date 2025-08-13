CREATE TABLE IF NOT EXISTS wallets
(
    id UUID PRIMARY KEY,
    balance NUMERIC(19, 2) NOT NULL,
    version INT NOT NULL
);