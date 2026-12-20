package io.github.bambino48.financecli.application.service;

import io.github.bambino48.financecli.application.port.in.CashFlowQuery;
import io.github.bambino48.financecli.application.port.in.CashFlowTotals;
import io.github.bambino48.financecli.application.port.in.ReadCashFlowUseCase;
import io.github.bambino48.financecli.domain.model.Money;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Objects;

/** Projects posted cash flow at the baseline's average daily rate. */
public final class ForecastCashFlowService {
    private final ReadCashFlowUseCase cashFlow;

    public ForecastCashFlowService(ReadCashFlowUseCase cashFlow) {
        this.cashFlow = Objects.requireNonNull(cashFlow, "cashFlow must not be null");
    }

    public List<CashFlowTotals> forecast(CashFlowQuery baseline, CashFlowQuery target) {
        if (!target.from().isAfter(baseline.to())) {
            throw new IllegalArgumentException("The forecast must start after the baseline ends.");
        }
        var baselineDays = days(baseline);
        var targetDays = days(target);
        return cashFlow.read(baseline).stream()
                .map(total -> new CashFlowTotals(
                        project(total.income(), baselineDays, targetDays),
                        project(total.expenses(), baselineDays, targetDays)))
                .toList();
    }

    private static BigDecimal days(CashFlowQuery period) {
        return BigDecimal.valueOf(ChronoUnit.DAYS.between(period.from(), period.to()) + 1);
    }

    private static Money project(Money amount, BigDecimal baselineDays, BigDecimal targetDays) {
        var projected = amount.amount()
                .multiply(targetDays)
                .divide(baselineDays, amount.amount().scale(), RoundingMode.HALF_EVEN);
        return new Money(projected, amount.currency());
    }
}
