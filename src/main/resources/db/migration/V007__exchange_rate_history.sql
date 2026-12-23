CREATE INDEX transfers_exchange_rate_history_idx ON transfers (
    currency_code, destination_currency_code, occurred_on DESC, recorded_at DESC, id DESC
) WHERE exchange_rate IS NOT NULL;

-- Project the original evidence, even when the transfer has been compensated.
CREATE VIEW exchange_rate_history AS
SELECT t.id AS transfer_id, t.currency_code AS source_currency_code,
       t.destination_currency_code, t.occurred_on, t.recorded_at,
       t.exchange_rate, t.rounding_mode, r.id AS reversal_id
FROM transfers t
LEFT JOIN operation_reversals r ON r.transfer_id = t.id
WHERE t.exchange_rate IS NOT NULL;
