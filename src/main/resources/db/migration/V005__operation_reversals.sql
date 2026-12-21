CREATE TABLE operation_reversals (
    id UUID PRIMARY KEY,
    external_id UUID UNIQUE REFERENCES external_transactions (id),
    transfer_id UUID UNIQUE REFERENCES transfers (id),
    recorded_at TIMESTAMPTZ NOT NULL,
    reason TEXT NOT NULL CHECK (char_length(reason) BETWEEN 1 AND 500),
    CHECK ((external_id IS NULL) <> (transfer_id IS NULL))
);

CREATE VIEW effective_external_transactions AS
SELECT original.*
FROM external_transactions original
WHERE NOT EXISTS (SELECT 1 FROM operation_reversals reversal WHERE reversal.external_id = original.id);
