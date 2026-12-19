package io.github.bambino48.financecli.domain.model;

import java.util.Objects;
import java.util.UUID;

/** Strongly typed identifier for a budget. */
public record BudgetId(UUID value) {
    public BudgetId {
        Objects.requireNonNull(value, "value must not be null");
    }

    public static BudgetId from(String value) {
        return new BudgetId(UUID.fromString(Objects.requireNonNull(value, "value must not be null")));
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
