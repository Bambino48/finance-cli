package io.github.bambino48.financecli.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import io.github.bambino48.financecli.domain.model.exception.InvalidDomainNameException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class SavingsGoalTest {
    private static final SavingsGoalId ID = SavingsGoalId.from("60000000-0000-0000-0000-000000000001");
    private static final Money TARGET = Money.of("350.25", "EUR");

    @Test
    void preservesTypedIdentityTrimmedNameAndExactCurrencyTarget() {
        var goal = new SavingsGoal(ID, "  Ordinateur  ", TARGET);

        assertThat(goal.id()).isEqualTo(ID);
        assertThat(goal.name()).isEqualTo("Ordinateur");
        assertThat(goal.target()).isEqualTo(Money.of("350.25", "EUR"));
        assertThat(new SavingsGoal(ID, "Transport", Money.of("350000", "XOF")).target())
                .isEqualTo(Money.of("350000", "XOF"));
        assertThat(goal.toString()).contains(ID.toString()).doesNotContain("Ordinateur", "350.25", "EUR");
    }

    @ParameterizedTest
    @ValueSource(strings = {"0.00", "-0.01"})
    void rejectsNonpositiveTargets(String amount) {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new SavingsGoal(ID, "Laptop", Money.of(amount, "EUR")))
                .withMessageContaining("target must be positive");
    }

    @Test
    void validatesNamesByUnicodeCodePointAndRejectsControlCharacters() {
        String name = "💻".repeat(100);
        assertThat(new SavingsGoal(ID, name, TARGET).name()).isEqualTo(name);
        for (String invalid : new String[] {" ", name + "a", "Trip\u001b[0m"}) {
            assertThatIllegalArgumentException()
                    .isThrownBy(() -> new SavingsGoal(ID, invalid, TARGET))
                    .isInstanceOf(InvalidDomainNameException.class);
        }
    }

    @Test
    void requiresAllComponentsAndValidIdentifiers() {
        assertThat(SavingsGoalId.from(ID.toString())).isEqualTo(ID);
        assertThatIllegalArgumentException().isThrownBy(() -> SavingsGoalId.from("invalid"));
        assertThatNullPointerException().isThrownBy(() -> new SavingsGoalId(null));
        assertThatNullPointerException().isThrownBy(() -> SavingsGoalId.from(null));
        assertThatNullPointerException().isThrownBy(() -> new SavingsGoal(null, "Laptop", TARGET));
        assertThatNullPointerException().isThrownBy(() -> new SavingsGoal(ID, null, TARGET));
        assertThatNullPointerException().isThrownBy(() -> new SavingsGoal(ID, "Laptop", null));
    }
}
