package io.github.bambino48.financecli.domain.model;

import io.github.bambino48.financecli.domain.model.exception.CurrencyMismatchException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/** A snapshot of the amount collected toward a savings goal. */
public record SavingsProgress(SavingsGoal goal, Money collected) {
    public SavingsProgress {
        Objects.requireNonNull(goal, "goal must not be null");
        Objects.requireNonNull(collected, "collected must not be null");
        var currency = goal.target().currency();
        if (!currency.equals(collected.currency())) {
            throw new CurrencyMismatchException(currency, collected.currency());
        }
        if (collected.isNegative()) {
            throw new IllegalArgumentException("Collected savings must not be negative");
        }
    }

    /** Returns the exact amount still needed, or zero once the target is reached. */
    public Money remaining() {
        Money difference = goal.target().subtract(collected);
        return difference.isPositive() ? difference : Money.zero(goal.target().currency());
    }

    /** Returns the uncapped percentage rounded to two decimal places for display. */
    public BigDecimal percentage() {
        return collected.amount().movePointRight(2).divide(goal.target().amount(), 2, RoundingMode.HALF_UP);
    }

    /** Uses exact amounts independently of the rounded display percentage. */
    public boolean reached() {
        return collected.compareAmount(goal.target()) >= 0;
    }

    @Override
    public String toString() {
        return "SavingsProgress[id=%s]".formatted(goal.id());
    }
}
