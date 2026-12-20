package io.github.bambino48.financecli.domain.model;

import java.util.Objects;
import java.util.UUID;

/** Strongly typed identifier for a savings goal. */
public record SavingsGoalId(UUID value) {
    public SavingsGoalId {
        Objects.requireNonNull(value, "value must not be null");
    }

    public static SavingsGoalId from(String value) {
        return new SavingsGoalId(UUID.fromString(Objects.requireNonNull(value, "value must not be null")));
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
