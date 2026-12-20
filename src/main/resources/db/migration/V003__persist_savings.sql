CREATE TABLE savings_goals (
    id UUID PRIMARY KEY,
    display_name TEXT NOT NULL,
    target_minor BIGINT NOT NULL,
    currency_code CHAR(3) NOT NULL,
    currency_fraction_digits SMALLINT NOT NULL,
    CONSTRAINT savings_goals_name_length CHECK (char_length(display_name) BETWEEN 1 AND 100),
    CONSTRAINT savings_goals_positive_target CHECK (target_minor > 0),
    CONSTRAINT savings_goals_currency_code CHECK (currency_code ~ '^[A-Z]{3}$'),
    CONSTRAINT savings_goals_fraction_digits CHECK (currency_fraction_digits BETWEEN 0 AND 9),
    CONSTRAINT savings_goals_currency_identity UNIQUE (id, currency_code, currency_fraction_digits)
);

CREATE TABLE savings_contributions (
    id UUID PRIMARY KEY,
    goal_id UUID NOT NULL,
    amount_minor BIGINT NOT NULL,
    currency_code CHAR(3) NOT NULL,
    currency_fraction_digits SMALLINT NOT NULL,
    occurred_on DATE NOT NULL,
    CONSTRAINT savings_contributions_positive_amount CHECK (amount_minor > 0),
    CONSTRAINT savings_contributions_goal_currency_fk
        FOREIGN KEY (goal_id, currency_code, currency_fraction_digits)
        REFERENCES savings_goals (id, currency_code, currency_fraction_digits) ON DELETE RESTRICT
);

CREATE INDEX savings_contributions_history_idx ON savings_contributions (goal_id, occurred_on DESC, id);
