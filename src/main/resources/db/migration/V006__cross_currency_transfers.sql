ALTER TABLE transfers
    DROP CONSTRAINT transfers_destination_currency_fk,
    ADD COLUMN destination_amount_minor BIGINT,
    ADD COLUMN destination_currency_code CHAR(3),
    ADD COLUMN destination_fraction_digits SMALLINT,
    ADD COLUMN exchange_rate NUMERIC,
    ADD COLUMN rounding_mode VARCHAR(11),
    ADD CONSTRAINT transfers_exchange_evidence CHECK (
        (destination_amount_minor IS NULL AND destination_currency_code IS NULL
            AND destination_fraction_digits IS NULL AND exchange_rate IS NULL AND rounding_mode IS NULL)
        OR
        (destination_amount_minor IS NOT NULL AND destination_amount_minor > 0
            AND destination_currency_code IS NOT NULL AND destination_currency_code <> currency_code
            AND destination_fraction_digits IS NOT NULL AND destination_fraction_digits BETWEEN 0 AND 9
            AND exchange_rate IS NOT NULL AND exchange_rate > 0 AND exchange_rate < 'Infinity'::numeric
            AND rounding_mode IS NOT NULL AND rounding_mode IN
                ('UP', 'DOWN', 'CEILING', 'FLOOR', 'HALF_UP', 'HALF_DOWN', 'HALF_EVEN', 'UNNECESSARY'))
    ),
    ADD COLUMN credited_amount_minor BIGINT GENERATED ALWAYS AS
        (COALESCE(destination_amount_minor, amount_minor)) STORED,
    ADD COLUMN credited_currency_code CHAR(3) GENERATED ALWAYS AS
        (COALESCE(destination_currency_code, currency_code)) STORED,
    ADD COLUMN credited_fraction_digits SMALLINT GENERATED ALWAYS AS
        (COALESCE(destination_fraction_digits, currency_fraction_digits)) STORED,
    ADD CONSTRAINT transfers_destination_currency_fk
        FOREIGN KEY (destination_account_id, credited_currency_code, credited_fraction_digits)
        REFERENCES accounts (id, currency_code, currency_fraction_digits) ON DELETE RESTRICT;
