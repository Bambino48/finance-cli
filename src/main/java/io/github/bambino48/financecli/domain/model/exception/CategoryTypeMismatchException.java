package io.github.bambino48.financecli.domain.model.exception;

import io.github.bambino48.financecli.domain.model.CategoryType;
import io.github.bambino48.financecli.domain.model.TransactionKind;

/** Raised when a category does not match the external transaction kind. */
public final class CategoryTypeMismatchException extends IllegalArgumentException {

    public CategoryTypeMismatchException(TransactionKind kind, CategoryType actual) {
        super("%s transaction requires %s category but was %s".formatted(kind, kind.requiredCategoryType(), actual));
    }
}
