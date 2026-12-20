package io.github.bambino48.financecli.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import io.github.bambino48.financecli.domain.model.exception.CurrencyMismatchException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class SavingsContributionsTest {
    private static final SavingsGoal GOAL =
            new SavingsGoal(new SavingsGoalId(new UUID(0, 1)), "Laptop", Money.of("50", "EUR"));
    private static final LocalDate DAY = LocalDate.of(2026, 1, 31);

    @Test
    void recordsDatedContributionsAndKeepsExactTotalsEvenAboveTheTarget() {
        var first = contribution(1, "50.01", "EUR");
        var second = contribution(2, "0.02", "EUR");
        var empty = new SavingsContributions(GOAL, List.of());
        var initial = empty.record(first);
        var updated = initial.record(second);

        assertThat(empty.total()).isEqualTo(Money.of("0", "EUR"));
        assertThat(initial.entries()).containsExactly(first);
        assertThat(initial.total()).isEqualTo(Money.of("50.01", "EUR"));
        assertThat(updated.goal()).isEqualTo(GOAL);
        assertThat(updated.entries()).containsExactly(first, second);
        assertThat(updated.total()).isEqualTo(Money.of("50.03", "EUR"));
        assertThat(second.occurredOn()).isEqualTo(DAY);
    }

    @Test
    void takesAnImmutableSnapshotOfExistingHistory() {
        var first = contribution(1, "1", "EUR");
        var entries = new ArrayList<>(List.of(first));
        var history = new SavingsContributions(GOAL, entries);
        entries.clear();

        assertThat(history.entries()).containsExactly(first);
        assertThatExceptionOfType(UnsupportedOperationException.class)
                .isThrownBy(() -> history.entries().add(first));
    }

    @Test
    void rejectsDuplicatesWrongGoalsAndOtherCurrenciesWithoutChangingHistory() {
        var first = contribution(1, "1", "EUR");
        var history = new SavingsContributions(GOAL, List.of(first));
        var foreignGoal = new SavingsGoalId(new UUID(0, 99));
        var foreign = new SavingsContribution(new UUID(0, 2), foreignGoal, Money.of("1", "EUR"), DAY);

        assertThatIllegalArgumentException()
                .isThrownBy(() -> history.record(contribution(1, "2", "EUR")))
                .withMessageContaining("Duplicate");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> history.record(foreign))
                .withMessageContaining("different savings goal");
        assertThatExceptionOfType(CurrencyMismatchException.class)
                .isThrownBy(() -> history.record(contribution(2, "2", "USD")));
        assertThat(history.entries()).containsExactly(first);
        assertThat(history.total()).isEqualTo(Money.of("1", "EUR"));
    }

    @Test
    void requiresPositiveDatedContributionsAndRedactsTheirAmounts() {
        assertThatIllegalArgumentException().isThrownBy(() -> contribution(1, "0", "EUR"));
        assertThatIllegalArgumentException().isThrownBy(() -> contribution(1, "-0.01", "EUR"));
        assertThatNullPointerException()
                .isThrownBy(() -> new SavingsContribution(new UUID(0, 1), GOAL.id(), Money.of("1", "EUR"), null));
        assertThat(contribution(1, "123.45", "EUR").toString()).doesNotContain("123.45", "EUR", DAY.toString());
    }

    private static SavingsContribution contribution(long id, String amount, String currency) {
        return new SavingsContribution(new UUID(0, id), GOAL.id(), Money.of(amount, currency), DAY);
    }
}
