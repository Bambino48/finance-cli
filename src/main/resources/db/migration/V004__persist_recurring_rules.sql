CREATE TABLE recurring_rules (
    id UUID PRIMARY KEY,
    account_id UUID NOT NULL,
    category_id UUID NOT NULL,
    transaction_kind TEXT NOT NULL,
    amount_minor BIGINT NOT NULL,
    currency_code CHAR(3) NOT NULL,
    currency_fraction_digits SMALLINT NOT NULL,
    first_occurrence_on DATE NOT NULL,
    frequency TEXT NOT NULL,
    description TEXT,
    CONSTRAINT recurring_rules_positive_amount CHECK (amount_minor > 0),
    CONSTRAINT recurring_rules_frequency CHECK (frequency IN ('WEEKLY', 'MONTHLY', 'YEARLY')),
    CONSTRAINT recurring_rules_description CHECK (description IS NULL OR char_length(description) BETWEEN 1 AND 500),
    CONSTRAINT recurring_rules_account_currency_fk
        FOREIGN KEY (account_id, currency_code, currency_fraction_digits)
        REFERENCES accounts (id, currency_code, currency_fraction_digits) ON DELETE RESTRICT,
    CONSTRAINT recurring_rules_category_kind_fk
        FOREIGN KEY (category_id, transaction_kind)
        REFERENCES categories (id, category_type) ON DELETE RESTRICT
);
