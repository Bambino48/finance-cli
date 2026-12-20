package io.github.bambino48.financecli.application.port.in;

import io.github.bambino48.financecli.domain.model.Money;

/** Gross posted income and expenses in one currency. */
public record CashFlowTotals(Money income, Money expenses) {
    public Money net() {
        return income.subtract(expenses);
    }
}
