package io.github.bambino48.financecli.application.port.in;

import io.github.bambino48.financecli.domain.model.Money;
import java.util.List;

/** An account balance snapshot with separate totals for each currency. */
public record FinancialDashboard(List<CurrencyBalance> balances) {
    public FinancialDashboard {
        balances = List.copyOf(balances);
    }

    public long accountCount() {
        return balances.stream().mapToLong(CurrencyBalance::accountCount).sum();
    }

    public record CurrencyBalance(Money total, long accountCount) {}
}
