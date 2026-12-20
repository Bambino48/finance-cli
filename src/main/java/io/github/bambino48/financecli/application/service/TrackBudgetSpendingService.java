package io.github.bambino48.financecli.application.service;

import io.github.bambino48.financecli.application.port.out.BudgetSpendingRepository;
import io.github.bambino48.financecli.domain.model.Budget;
import io.github.bambino48.financecli.domain.model.BudgetStatus;
import io.github.bambino48.financecli.domain.model.Money;
import java.util.Objects;

/** Calculates spending for a budget using its category, period and currency. */
public final class TrackBudgetSpendingService {
    private final BudgetSpendingRepository spending;

    public TrackBudgetSpendingService(BudgetSpendingRepository spending) {
        this.spending = Objects.requireNonNull(spending, "spending must not be null");
    }

    public Money totalSpent(Budget budget) {
        Objects.requireNonNull(budget, "budget must not be null");
        return spending.sumExpenses(
                budget.category().id(), budget.period(), budget.spendingLimit().currency());
    }

    public BudgetStatus status(Budget budget) {
        return new BudgetStatus(budget, totalSpent(budget));
    }
}
