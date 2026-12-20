package io.github.bambino48.financecli.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import io.github.bambino48.financecli.domain.model.exception.CurrencyMismatchException;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class SavingsProgressTest {
    private static final SavingsGoalId ID = new SavingsGoalId(new UUID(0, 1));
    private static final SavingsGoal GOAL = new SavingsGoal(ID, "Laptop", Money.of("300", "EUR"));

    @ParameterizedTest
    @CsvSource({
        "0, 300, 0.00, false",
        "100, 200, 33.33, false",
        "200, 100, 66.67, false",
        "300, 0, 100.00, true",
        "450, 0, 150.00, true"
    })
    void calculatesRemainingAmountPercentageAndCompletion(
            String collected, String remaining, String percentage, boolean reached) {
        var progress = new SavingsProgress(GOAL, Money.of(collected, "EUR"));
        assertThat(progress.remaining()).isEqualTo(Money.of(remaining, "EUR"));
        assertThat(progress.percentage().toPlainString()).isEqualTo(percentage);
        assertThat(progress.reached()).isEqualTo(reached);
    }

    @Test
    void evaluatesCompletionExactlyEvenIfTheDisplayedPercentageRoundsToOneHundred() {
        var progress = new SavingsProgress(GOAL, Money.of("299.99", "EUR"));
        assertThat(progress.percentage().toPlainString()).isEqualTo("100.00");
        assertThat(progress.reached()).isFalse();
        assertThat(progress.remaining()).isEqualTo(Money.of("0.01", "EUR"));
    }

    @Test
    void evaluatesProgressFromRecordedContributionsWithoutExposingAmountsInDiagnostics() {
        var history = new SavingsContributions(GOAL, List.of());
        var contribution =
                new SavingsContribution(new UUID(0, 2), ID, Money.of("100", "EUR"), LocalDate.of(2026, 1, 31));
        var progress = history.record(contribution).progress();

        assertThat(history.progress().collected()).isEqualTo(Money.of("0", "EUR"));
        assertThat(progress.goal()).isEqualTo(GOAL);
        assertThat(progress.collected()).isEqualTo(Money.of("100", "EUR"));
        assertThat(progress.percentage().toPlainString()).isEqualTo("33.33");
        assertThat(progress.toString()).isEqualTo("SavingsProgress[id=" + ID + "]");
    }

    @Test
    void rejectsMissingNegativeAndForeignCurrencyTotals() {
        assertThatNullPointerException().isThrownBy(() -> new SavingsProgress(GOAL, null));
        assertThatNullPointerException().isThrownBy(() -> new SavingsProgress(null, Money.of("0", "EUR")));
        assertThatIllegalArgumentException().isThrownBy(() -> new SavingsProgress(GOAL, Money.of("-0.01", "EUR")));
        assertThatExceptionOfType(CurrencyMismatchException.class)
                .isThrownBy(() -> new SavingsProgress(GOAL, Money.of("100", "USD")));
    }
}
