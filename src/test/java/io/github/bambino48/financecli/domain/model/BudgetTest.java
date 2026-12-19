package io.github.bambino48.financecli.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class BudgetTest {
    private static final BudgetId ID = BudgetId.from("00000000-0000-0000-0000-000000000001");
    private static final CategoryId CATEGORY_ID = CategoryId.from("00000000-0000-0000-0000-000000000002");
    private static final Category TRANSPORT =
            new Category(CATEGORY_ID, new CategoryName("Transport"), CategoryType.EXPENSE);
    private static final Money LIMIT = Money.of("50.25", "EUR");

    @Test
    void preservesItsIdentityCategoryAndExactLimit() {
        var budget = new Budget(ID, TRANSPORT, LIMIT);

        assertThat(budget.id()).isEqualTo(ID);
        assertThat(budget.category()).isEqualTo(TRANSPORT);
        assertThat(budget.spendingLimit()).isEqualTo(Money.of("50.25", "EUR"));
        assertThat(new Budget(ID, TRANSPORT, Money.of("1", "XOF")).spendingLimit())
                .isEqualTo(Money.of("1", "XOF"));
    }

    @Test
    void rejectsIncomeCategories() {
        var income = new Category(CATEGORY_ID, new CategoryName("Salary"), CategoryType.INCOME);

        assertThatIllegalArgumentException()
                .isThrownBy(() -> new Budget(ID, income, LIMIT))
                .withMessageContaining("expense category");
    }

    @ParameterizedTest
    @ValueSource(strings = {"0.00", "-0.01"})
    void rejectsNonpositiveLimits(String amount) {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new Budget(ID, TRANSPORT, Money.of(amount, "EUR")))
                .withMessageContaining("must be positive");
    }

    @Test
    void requiresEveryComponent() {
        assertThatNullPointerException().isThrownBy(() -> new Budget(null, TRANSPORT, LIMIT));
        assertThatNullPointerException().isThrownBy(() -> new Budget(ID, null, LIMIT));
        assertThatNullPointerException().isThrownBy(() -> new Budget(ID, TRANSPORT, null));
    }

    @Test
    void validatesBudgetIdentifiersAndRedactsDiagnostics() {
        assertThat(BudgetId.from(ID.toString())).isEqualTo(ID);
        assertThatIllegalArgumentException().isThrownBy(() -> BudgetId.from("invalid"));
        assertThatNullPointerException().isThrownBy(() -> new BudgetId(null));
        assertThat(new Budget(ID, TRANSPORT, LIMIT).toString())
                .contains(ID.toString())
                .doesNotContain("Transport", "50.25", "EUR", CATEGORY_ID.toString());
    }
}
