package io.github.bambino48.financecli.domain.model;

import io.github.bambino48.financecli.domain.model.exception.CurrencyMismatchException;
import java.util.Objects;
import java.util.Optional;

/** A budget and its posted spending at the time of evaluation. */
public record BudgetStatus(Budget budget, Money spent) {
    public BudgetStatus {
        Objects.requireNonNull(budget, "budget must not be null");
        Objects.requireNonNull(spent, "spent must not be null");
        var currency = budget.spendingLimit().currency();
        if (!currency.equals(spent.currency())) {
            throw new CurrencyMismatchException(currency, spent.currency());
        }
        if (spent.isNegative()) {
            throw new IllegalArgumentException("Budget spending must not be negative");
        }
    }

    /** Returns the exact amount over the limit when an alert is warranted. */
    public Optional<Money> overspendingAlert() {
        Money excess = spent.subtract(budget.spendingLimit());
        return excess.isPositive() ? Optional.of(excess) : Optional.empty();
    }

    @Override
    public String toString() {
        return "BudgetStatus[id=%s]".formatted(budget.id());
    }
}
