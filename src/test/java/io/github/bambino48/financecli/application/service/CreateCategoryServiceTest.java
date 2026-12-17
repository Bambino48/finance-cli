package io.github.bambino48.financecli.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.bambino48.financecli.application.exception.CategoryAlreadyExistsException;
import io.github.bambino48.financecli.application.exception.GeneratedIdentifierConflictException;
import io.github.bambino48.financecli.application.port.in.CreateCategoryCommand;
import io.github.bambino48.financecli.application.port.out.InMemoryFinancialStore;
import io.github.bambino48.financecli.domain.model.Category;
import io.github.bambino48.financecli.domain.model.CategoryId;
import io.github.bambino48.financecli.domain.model.CategoryName;
import io.github.bambino48.financecli.domain.model.CategoryType;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class CreateCategoryServiceTest {

    private static final CategoryId FIRST_ID = categoryId("00000000-0000-0000-0000-000000000011");
    private static final CategoryId SECOND_ID = categoryId("00000000-0000-0000-0000-000000000012");
    private final InMemoryFinancialStore store = new InMemoryFinancialStore();

    @Test
    void createsAndPersistsAnImmutableCategory() {
        CreateCategoryService service = new CreateCategoryService(store, () -> FIRST_ID);

        Category created = service.create(new CreateCategoryCommand(new CategoryName("Salary"), CategoryType.INCOME));

        assertThat(created.id()).isEqualTo(FIRST_ID);
        assertThat(store.findById(FIRST_ID)).contains(created);
    }

    @Test
    void acceptsTheSameNormalizedNameForDifferentTypes() {
        new CreateCategoryService(store, () -> FIRST_ID)
                .create(new CreateCategoryCommand(new CategoryName("Other"), CategoryType.INCOME));
        CreateCategoryService expenseService = new CreateCategoryService(store, () -> SECOND_ID);

        Category expense =
                expenseService.create(new CreateCategoryCommand(new CategoryName("OTHER"), CategoryType.EXPENSE));

        assertThat(store.findById(SECOND_ID)).contains(expense);
    }

    @Test
    void reportsScopedNameConflictWithoutDisclosingTheName() {
        new CreateCategoryService(store, () -> FIRST_ID)
                .create(new CreateCategoryCommand(new CategoryName("Other"), CategoryType.INCOME));
        CreateCategoryService duplicate = new CreateCategoryService(store, () -> SECOND_ID);

        assertThatThrownBy(() ->
                        duplicate.create(new CreateCategoryCommand(new CategoryName("OTHER"), CategoryType.INCOME)))
                .isInstanceOf(CategoryAlreadyExistsException.class)
                .hasMessage("A category with the requested name and type already exists")
                .hasMessageNotContaining("OTHER");
        assertThat(store.findById(SECOND_ID)).isEmpty();
    }

    @Test
    void reportsGeneratedIdentifierConflictWithoutDisclosingTheIdentifier() {
        new CreateCategoryService(store, () -> FIRST_ID)
                .create(new CreateCategoryCommand(new CategoryName("Salary"), CategoryType.INCOME));
        CreateCategoryService duplicateIdentifier = new CreateCategoryService(store, () -> FIRST_ID);

        assertThatThrownBy(() -> duplicateIdentifier.create(
                        new CreateCategoryCommand(new CategoryName("Food"), CategoryType.EXPENSE)))
                .isInstanceOf(GeneratedIdentifierConflictException.class)
                .hasMessage("Generated identifier conflicts with an existing category")
                .hasMessageNotContaining(FIRST_ID.value().toString());
    }

    @Test
    void validatesDependenciesCommandAndGeneratedIdentifier() {
        assertThatNullPointerException()
                .isThrownBy(() -> new CreateCategoryService(null, () -> FIRST_ID))
                .withMessage("categories must not be null");
        assertThatNullPointerException()
                .isThrownBy(() -> new CreateCategoryService(store, null))
                .withMessage("identifiers must not be null");
        assertThatNullPointerException()
                .isThrownBy(() -> new CreateCategoryService(store, () -> FIRST_ID).create(null))
                .withMessage("command must not be null");
        assertThatNullPointerException()
                .isThrownBy(() -> new CreateCategoryService(store, () -> null)
                        .create(new CreateCategoryCommand(new CategoryName("Food"), CategoryType.EXPENSE)))
                .withMessage("generated category identifier must not be null");
        assertThatNullPointerException()
                .isThrownBy(() -> new CreateCategoryCommand(null, CategoryType.EXPENSE))
                .withMessage("name must not be null");
        assertThatNullPointerException()
                .isThrownBy(() -> new CreateCategoryCommand(new CategoryName("Food"), null))
                .withMessage("type must not be null");
    }

    private static CategoryId categoryId(String value) {
        return new CategoryId(UUID.fromString(value));
    }
}
