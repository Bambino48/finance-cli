package io.github.bambino48.financecli.domain.model;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Objects;

/** An inclusive interval of financial dates for a budget. */
public record BudgetPeriod(LocalDate startInclusive, LocalDate endInclusive) {
    public BudgetPeriod {
        Objects.requireNonNull(startInclusive, "startInclusive must not be null");
        Objects.requireNonNull(endInclusive, "endInclusive must not be null");
        if (endInclusive.isBefore(startInclusive)) {
            throw new IllegalArgumentException("Budget period end must not be before its start");
        }
    }

    public static BudgetPeriod monthly(YearMonth month) {
        Objects.requireNonNull(month, "month must not be null");
        return new BudgetPeriod(month.atDay(1), month.atEndOfMonth());
    }

    public boolean contains(LocalDate occurredOn) {
        Objects.requireNonNull(occurredOn, "occurredOn must not be null");
        return !occurredOn.isBefore(startInclusive) && !occurredOn.isAfter(endInclusive);
    }
}
