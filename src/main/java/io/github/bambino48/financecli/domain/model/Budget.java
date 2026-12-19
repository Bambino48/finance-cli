package io.github.bambino48.financecli.domain.model;

import java.util.Objects;

/** An immutable spending limit in one currency for an expense category and period. */
public record Budget(BudgetId id, Category category, Money spendingLimit, BudgetPeriod period) {
    public Budget {
        Objects.requireNonNull(id, "id must not be null");
        Objects.requireNonNull(category, "category must not be null");
        Objects.requireNonNull(spendingLimit, "spendingLimit must not be null");
        Objects.requireNonNull(period, "period must not be null");
        if (category.type() != CategoryType.EXPENSE) {
            throw new IllegalArgumentException("A budget requires an expense category");
        }
        if (!spendingLimit.isPositive()) {
            throw new IllegalArgumentException("A budget spending limit must be positive");
        }
    }

    @Override
    public String toString() {
        return "Budget[id=%s]".formatted(id);
    }
}
