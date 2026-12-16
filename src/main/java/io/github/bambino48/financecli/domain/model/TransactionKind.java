package io.github.bambino48.financecli.domain.model;

/** The supported external cash-flow directions. */
public enum TransactionKind {
    INCOME(CategoryType.INCOME),
    EXPENSE(CategoryType.EXPENSE);

    private final CategoryType requiredCategoryType;

    TransactionKind(CategoryType requiredCategoryType) {
        this.requiredCategoryType = requiredCategoryType;
    }

    public CategoryType requiredCategoryType() {
        return requiredCategoryType;
    }
}
