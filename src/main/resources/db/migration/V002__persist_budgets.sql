CREATE TABLE budgets (
    id UUID PRIMARY KEY,
    category_id UUID NOT NULL,
    category_type TEXT NOT NULL DEFAULT 'EXPENSE',
    limit_minor BIGINT NOT NULL,
    currency_code CHAR(3) NOT NULL,
    currency_fraction_digits SMALLINT NOT NULL,
    starts_on DATE NOT NULL,
    ends_on DATE NOT NULL,
    CONSTRAINT budgets_expense_category CHECK (category_type = 'EXPENSE'),
    CONSTRAINT budgets_positive_limit CHECK (limit_minor > 0),
    CONSTRAINT budgets_currency_code CHECK (currency_code ~ '^[A-Z]{3}$'),
    CONSTRAINT budgets_fraction_digits CHECK (currency_fraction_digits BETWEEN 0 AND 9),
    CONSTRAINT budgets_period CHECK (starts_on <= ends_on),
    CONSTRAINT budgets_category_fk FOREIGN KEY (category_id, category_type)
        REFERENCES categories (id, category_type) ON DELETE RESTRICT,
    CONSTRAINT budgets_category_currency_period_unique
        UNIQUE (category_id, currency_code, starts_on, ends_on)
);

CREATE INDEX budgets_page_idx ON budgets (starts_on DESC, ends_on DESC, id);
