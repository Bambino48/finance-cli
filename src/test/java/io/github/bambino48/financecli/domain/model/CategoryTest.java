package io.github.bambino48.financecli.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class CategoryTest {

    private static final CategoryId ID = new CategoryId(UUID.fromString("9eebdf59-df42-452c-84bf-d351307f8431"));

    @Test
    void createsTypedImmutableCategories() {
        Category income = new Category(ID, new CategoryName("Salary"), CategoryType.INCOME);
        Category expense = new Category(ID, new CategoryName("Transport"), CategoryType.EXPENSE);

        assertThat(income.type()).isEqualTo(CategoryType.INCOME);
        assertThat(expense.type()).isEqualTo(CategoryType.EXPENSE);
    }

    @Test
    void rejectsNullComponents() {
        CategoryName name = new CategoryName("Transport");

        assertThatNullPointerException().isThrownBy(() -> new Category(null, name, CategoryType.EXPENSE));
        assertThatNullPointerException().isThrownBy(() -> new Category(ID, null, CategoryType.EXPENSE));
        assertThatNullPointerException().isThrownBy(() -> new Category(ID, name, null));
    }
}
