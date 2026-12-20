package io.github.bambino48.financecli.domain.model;

import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

/** A dated, positive contribution to a savings goal. */
public record SavingsContribution(UUID id, SavingsGoalId goalId, Money amount, LocalDate occurredOn) {
    public SavingsContribution {
        Objects.requireNonNull(id, "id must not be null");
        Objects.requireNonNull(goalId, "goalId must not be null");
        Objects.requireNonNull(amount, "amount must not be null");
        Objects.requireNonNull(occurredOn, "occurredOn must not be null");
        if (!amount.isPositive()) {
            throw new IllegalArgumentException("A savings contribution must be positive");
        }
    }

    @Override
    public String toString() {
        return "SavingsContribution[id=%s]".formatted(id);
    }
}
