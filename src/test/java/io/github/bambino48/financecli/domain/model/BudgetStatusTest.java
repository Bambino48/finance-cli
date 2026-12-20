package io.github.bambino48.financecli.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import io.github.bambino48.financecli.application.service.TrackBudgetSpendingService;
import io.github.bambino48.financecli.domain.model.exception.CurrencyMismatchException;
import java.time.YearMonth;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class BudgetStatusTest {
    private static final Budget BUDGET = new Budget(
            new BudgetId(new UUID(0, 1)),
            new Category(new CategoryId(new UUID(0, 2)), new CategoryName("Food"), CategoryType.EXPENSE),
            Money.of("50.25", "EUR"),
            BudgetPeriod.monthly(YearMonth.of(2026, 1)));

    @ParameterizedTest
    @ValueSource(strings = {"0", "50.24", "50.25"})
    void doesNotAlertWhenSpendingIsAtOrBelowTheLimit(String amount) {
        assertThat(new BudgetStatus(BUDGET, Money.of(amount, "EUR")).overspendingAlert())
                .isEmpty();
    }

    @Test
    void alertsForOneMinorUnitOverTheLimitAndKeepsBudgetContext() {
        var spending = Money.of("50.26", "EUR");
        var service = new TrackBudgetSpendingService((category, period, currency) -> spending);
        BudgetStatus status = service.status(BUDGET);

        assertThat(status.budget()).isEqualTo(BUDGET);
        assertThat(status.spent()).isEqualTo(spending);
        assertThat(status.overspendingAlert()).contains(Money.of("0.01", "EUR"));
        assertThat(status.toString()).doesNotContain("Food", "50.25", "50.26");
    }

    @Test
    void rejectsInvalidSpendingTotals() {
        assertThatExceptionOfType(CurrencyMismatchException.class)
                .isThrownBy(() -> new BudgetStatus(BUDGET, Money.of("51", "USD")));
        assertThatIllegalArgumentException().isThrownBy(() -> new BudgetStatus(BUDGET, Money.of("-0.01", "EUR")));
        assertThatNullPointerException().isThrownBy(() -> new BudgetStatus(BUDGET, null));
        assertThatNullPointerException().isThrownBy(() -> new BudgetStatus(null, Money.of("0", "EUR")));
    }
}
