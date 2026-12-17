CREATE TABLE accounts (
    id UUID PRIMARY KEY,
    display_name TEXT NOT NULL,
    normalized_name TEXT NOT NULL,
    currency_code CHAR(3) NOT NULL,
    currency_fraction_digits SMALLINT NOT NULL,
    balance_minor BIGINT NOT NULL DEFAULT 0,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT accounts_display_name_length CHECK (char_length(display_name) BETWEEN 1 AND 100),
    CONSTRAINT accounts_normalized_name_not_blank CHECK (char_length(normalized_name) >= 1),
    CONSTRAINT accounts_currency_code_format CHECK (currency_code ~ '^[A-Z]{3}$'),
    CONSTRAINT accounts_fraction_digits_range CHECK (currency_fraction_digits BETWEEN 0 AND 9),
    CONSTRAINT accounts_balance_nonnegative CHECK (balance_minor >= 0),
    CONSTRAINT accounts_version_nonnegative CHECK (version >= 0),
    CONSTRAINT accounts_normalized_name_unique UNIQUE (normalized_name),
    CONSTRAINT accounts_currency_identity_unique UNIQUE (id, currency_code, currency_fraction_digits)
);

CREATE TABLE categories (
    id UUID PRIMARY KEY,
    display_name TEXT NOT NULL,
    normalized_name TEXT NOT NULL,
    category_type TEXT NOT NULL,
    CONSTRAINT categories_display_name_length CHECK (char_length(display_name) BETWEEN 1 AND 80),
    CONSTRAINT categories_normalized_name_not_blank CHECK (char_length(normalized_name) >= 1),
    CONSTRAINT categories_type_valid CHECK (category_type IN ('INCOME', 'EXPENSE')),
    CONSTRAINT categories_type_name_unique UNIQUE (category_type, normalized_name),
    CONSTRAINT categories_type_identity_unique UNIQUE (id, category_type)
);

CREATE TABLE external_transactions (
    id UUID PRIMARY KEY,
    account_id UUID NOT NULL,
    category_id UUID NOT NULL,
    transaction_kind TEXT NOT NULL,
    amount_minor BIGINT NOT NULL,
    currency_code CHAR(3) NOT NULL,
    currency_fraction_digits SMALLINT NOT NULL,
    occurred_on DATE NOT NULL,
    recorded_at TIMESTAMPTZ NOT NULL,
    description TEXT,
    CONSTRAINT external_transactions_kind_valid CHECK (transaction_kind IN ('INCOME', 'EXPENSE')),
    CONSTRAINT external_transactions_amount_positive CHECK (amount_minor > 0),
    CONSTRAINT external_transactions_currency_code_format CHECK (currency_code ~ '^[A-Z]{3}$'),
    CONSTRAINT external_transactions_fraction_digits_range CHECK (currency_fraction_digits BETWEEN 0 AND 9),
    CONSTRAINT external_transactions_description_length CHECK (description IS NULL OR char_length(description) BETWEEN 1 AND 500),
    CONSTRAINT external_transactions_account_currency_fk
        FOREIGN KEY (account_id, currency_code, currency_fraction_digits)
        REFERENCES accounts (id, currency_code, currency_fraction_digits) ON DELETE RESTRICT,
    CONSTRAINT external_transactions_category_kind_fk
        FOREIGN KEY (category_id, transaction_kind)
        REFERENCES categories (id, category_type) ON DELETE RESTRICT
);

CREATE TABLE transfers (
    id UUID PRIMARY KEY,
    source_account_id UUID NOT NULL,
    destination_account_id UUID NOT NULL,
    amount_minor BIGINT NOT NULL,
    currency_code CHAR(3) NOT NULL,
    currency_fraction_digits SMALLINT NOT NULL,
    occurred_on DATE NOT NULL,
    recorded_at TIMESTAMPTZ NOT NULL,
    description TEXT,
    CONSTRAINT transfers_distinct_accounts CHECK (source_account_id <> destination_account_id),
    CONSTRAINT transfers_amount_positive CHECK (amount_minor > 0),
    CONSTRAINT transfers_currency_code_format CHECK (currency_code ~ '^[A-Z]{3}$'),
    CONSTRAINT transfers_fraction_digits_range CHECK (currency_fraction_digits BETWEEN 0 AND 9),
    CONSTRAINT transfers_description_length CHECK (description IS NULL OR char_length(description) BETWEEN 1 AND 500),
    CONSTRAINT transfers_source_currency_fk
        FOREIGN KEY (source_account_id, currency_code, currency_fraction_digits)
        REFERENCES accounts (id, currency_code, currency_fraction_digits) ON DELETE RESTRICT,
    CONSTRAINT transfers_destination_currency_fk
        FOREIGN KEY (destination_account_id, currency_code, currency_fraction_digits)
        REFERENCES accounts (id, currency_code, currency_fraction_digits) ON DELETE RESTRICT
);

CREATE INDEX external_transactions_account_history_idx
    ON external_transactions (account_id, occurred_on DESC, recorded_at DESC, id);
CREATE INDEX external_transactions_category_history_idx
    ON external_transactions (category_id, occurred_on DESC, recorded_at DESC, id);
CREATE INDEX transfers_source_history_idx
    ON transfers (source_account_id, occurred_on DESC, recorded_at DESC, id);
CREATE INDEX transfers_destination_history_idx
    ON transfers (destination_account_id, occurred_on DESC, recorded_at DESC, id);
