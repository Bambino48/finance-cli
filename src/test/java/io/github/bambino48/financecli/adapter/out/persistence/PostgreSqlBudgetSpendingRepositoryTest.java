package io.github.bambino48.financecli.adapter.out.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import io.github.bambino48.financecli.adapter.out.persistence.exception.PersistenceAccessException;
import io.github.bambino48.financecli.application.service.TrackBudgetSpendingService;
import io.github.bambino48.financecli.domain.model.Budget;
import io.github.bambino48.financecli.domain.model.BudgetId;
import io.github.bambino48.financecli.domain.model.BudgetPeriod;
import io.github.bambino48.financecli.domain.model.Category;
import io.github.bambino48.financecli.domain.model.CategoryId;
import io.github.bambino48.financecli.domain.model.CategoryName;
import io.github.bambino48.financecli.domain.model.CategoryType;
import io.github.bambino48.financecli.domain.model.Money;
import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class PostgreSqlBudgetSpendingRepositoryTest {
    private static final Budget BUDGET = new Budget(
            new BudgetId(new UUID(0, 1)),
            new Category(new CategoryId(new UUID(0, 2)), new CategoryName("Food"), CategoryType.EXPENSE),
            Money.of("100", "EUR"),
            BudgetPeriod.monthly(YearMonth.of(2026, 1)));

    @Test
    void keepsExactTotalsBeyondTheRangeOfOneStoredExpense() {
        var source = QueryJdbcStub.returning(Map.of("total_minor", new BigDecimal("18446744073709551614")));
        var service = new TrackBudgetSpendingService(new PostgreSqlBudgetSpendingRepository(source));

        assertThat(service.totalSpent(BUDGET)).isEqualTo(Money.of("184467440737095516.14", "EUR"));
    }

    @Test
    void returnsZeroInTheBudgetCurrencyForAnEmptyAggregate() {
        var source = QueryJdbcStub.returning(Map.of("total_minor", BigDecimal.ZERO));
        assertThat(new TrackBudgetSpendingService(new PostgreSqlBudgetSpendingRepository(source)).totalSpent(BUDGET))
                .isEqualTo(Money.of("0", "EUR"));
    }

    @Test
    void reportsMissingAggregateAndSqlFailuresAsPersistenceErrors() {
        var missing = new TrackBudgetSpendingService(new PostgreSqlBudgetSpendingRepository(QueryJdbcStub.returning()));
        var broken = new TrackBudgetSpendingService(new PostgreSqlBudgetSpendingRepository(QueryJdbcStub.failing()));
        assertThatExceptionOfType(PersistenceAccessException.class).isThrownBy(() -> missing.totalSpent(BUDGET));
        assertThatExceptionOfType(PersistenceAccessException.class).isThrownBy(() -> broken.totalSpent(BUDGET));
    }

    @Test
    void passesTheBudgetScopeToTheRepository() {
        var service = new TrackBudgetSpendingService((category, period, currency) -> {
            assertThat(category).isEqualTo(BUDGET.category().id());
            assertThat(period).isEqualTo(BUDGET.period());
            assertThat(currency).isEqualTo(BUDGET.spendingLimit().currency());
            return Money.of("10.05", "EUR");
        });

        assertThat(service.totalSpent(BUDGET)).isEqualTo(Money.of("10.05", "EUR"));
    }
}
