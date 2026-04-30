CREATE TABLE IF NOT EXISTS exchange_rates (
    from_currency VARCHAR(3)     NOT NULL,
    to_currency   VARCHAR(3)     NOT NULL,
    rate          NUMERIC(18, 6) NOT NULL,
    CONSTRAINT pk_exchange_rates       PRIMARY KEY (from_currency, to_currency),
    CONSTRAINT chk_from_currency       CHECK (from_currency IN ('USD', 'ARS', 'EUR')),
    CONSTRAINT chk_to_currency         CHECK (to_currency   IN ('USD', 'ARS', 'EUR')),
    CONSTRAINT chk_different_currencies CHECK (from_currency <> to_currency)
);

INSERT INTO exchange_rates (from_currency, to_currency, rate) VALUES
    ('USD', 'ARS', 1400.000000),
    ('USD', 'EUR', 0.833333),
    ('ARS', 'USD', 0.000714),
    ('ARS', 'EUR', 0.000625),
    ('EUR', 'USD', 1.200000),
    ('EUR', 'ARS', 1600.000000);
