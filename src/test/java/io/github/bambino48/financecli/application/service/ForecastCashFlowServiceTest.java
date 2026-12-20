package io.github.bambino48.financecli.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import io.github.bambino48.financecli.application.port.in.CashFlowQuery;
import io.github.bambino48.financecli.application.port.in.CashFlowTotals;
import io.github.bambino48.financecli.domain.model.Money;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

class ForecastCashFlowServiceTest {
    @Test
    void roundsOnlyTheFinalTotalsByCurrencyAndIncludesLeapDay() {
        var baseline = period("2028-02-28", "2028-02-29");
        var target = period("2028-03-01", "2028-03-03");
        var service = new ForecastCashFlowService(query -> {
            assertThat(query).isEqualTo(baseline);
            return List.of(totals("1", "3", "XOF"), totals("0.001", "0.003", "KWD"));
        });

        var forecast = service.forecast(baseline, target);
        assertThat(forecast).containsExactly(totals("2", "4", "XOF"), totals("0.002", "0.004", "KWD"));
        assertThat(forecast.getFirst().net()).isEqualTo(Money.of("-2", "XOF"));
        assertThat(service.forecast(baseline, target)).isEqualTo(forecast);
    }

    @Test
    void doesNotRoundNonTerminatingDailyRatesBeforeScalingTheForecast() {
        var service =
                new ForecastCashFlowService(query -> List.of(totals("1", "2", "XOF"), totals("0.001", "0.002", "KWD")));
        var forecast = service.forecast(period("2026-01-01", "2026-01-03"), period("2026-02-01", "2026-02-06"));

        assertThat(forecast).containsExactly(totals("2", "4", "XOF"), totals("0.002", "0.004", "KWD"));
    }

    @Test
    void preservesLargeExactAmountsForEqualLengthSingleDayPeriods() {
        var original = totals("18446744073709551.614", "0.001", "KWD");
        var service = new ForecastCashFlowService(query -> List.of(original));

        assertThat(service.forecast(period("2026-01-31", "2026-01-31"), period("2026-02-01", "2026-02-01")))
                .containsExactly(original);
    }

    @Test
    void returnsAnEmptyForecastWithoutBaselineTransactions() {
        var service = new ForecastCashFlowService(query -> List.of());

        assertThat(service.forecast(period("2026-01-01", "2026-01-31"), period("2026-02-01", "2026-02-28")))
                .isEmpty();
    }

    @Test
    void rejectsOverlapsBeforeReadingTransactions() {
        var service = new ForecastCashFlowService(query -> {
            throw new AssertionError("Overlapping periods must not query storage");
        });

        assertThatIllegalArgumentException()
                .isThrownBy(
                        () -> service.forecast(period("2026-01-01", "2026-01-31"), period("2026-01-31", "2026-02-28")));
    }

    private static CashFlowQuery period(String from, String to) {
        return new CashFlowQuery(LocalDate.parse(from), LocalDate.parse(to));
    }

    private static CashFlowTotals totals(String income, String expenses, String currency) {
        return new CashFlowTotals(Money.of(income, currency), Money.of(expenses, currency));
    }
}
