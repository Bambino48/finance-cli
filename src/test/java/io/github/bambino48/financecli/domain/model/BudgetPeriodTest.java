package io.github.bambino48.financecli.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.time.LocalDate;
import java.time.YearMonth;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class BudgetPeriodTest {
    @ParameterizedTest
    @CsvSource({"2024-02, 2024-02-29", "2025-02, 2025-02-28", "2026-04, 2026-04-30", "2026-12, 2026-12-31"})
    void usesTheCalendarMonthBoundaries(String monthText, String endText) {
        YearMonth month = YearMonth.parse(monthText);
        BudgetPeriod period = BudgetPeriod.monthly(month);

        assertThat(period.startInclusive()).isEqualTo(month.atDay(1));
        assertThat(period.endInclusive()).isEqualTo(LocalDate.parse(endText));
        assertThat(period.contains(period.startInclusive())).isTrue();
        assertThat(period.contains(period.endInclusive())).isTrue();
        assertThat(period.contains(period.startInclusive().minusDays(1))).isFalse();
        assertThat(period.contains(period.endInclusive().plusDays(1))).isFalse();
    }

    @Test
    void assignsNewYearToTheNextMonthOnly() {
        YearMonth december = YearMonth.of(2026, 12);
        var current = BudgetPeriod.monthly(december);
        var next = BudgetPeriod.monthly(december.plusMonths(1));
        LocalDate newYear = LocalDate.of(2027, 1, 1);

        assertThat(current.endInclusive().plusDays(1)).isEqualTo(next.startInclusive());
        assertThat(current.contains(newYear)).isFalse();
        assertThat(next.contains(newYear)).isTrue();
    }

    @Test
    void acceptsAnExplicitSingleDayPeriod() {
        LocalDate day = LocalDate.of(2026, 3, 10);
        var period = new BudgetPeriod(day, day);
        assertThat(period.contains(day)).isTrue();
        assertThat(period.contains(day.plusDays(1))).isFalse();
    }

    @Test
    void rejectsReversedDatesAndMissingInputs() {
        LocalDate day = LocalDate.of(2026, 3, 10);
        assertThatIllegalArgumentException().isThrownBy(() -> new BudgetPeriod(day, day.minusDays(1)));
        assertThatNullPointerException().isThrownBy(() -> new BudgetPeriod(null, day));
        assertThatNullPointerException().isThrownBy(() -> new BudgetPeriod(day, null));
        assertThatNullPointerException().isThrownBy(() -> BudgetPeriod.monthly(null));
        assertThatNullPointerException().isThrownBy(() -> new BudgetPeriod(day, day).contains(null));
    }
}
