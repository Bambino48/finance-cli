package io.github.bambino48.financecli.domain.model;

import io.github.bambino48.financecli.domain.model.exception.CategoryTypeMismatchException;
import io.github.bambino48.financecli.domain.model.exception.InvalidTransactionAmountException;
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

/** An immutable rule describing a recurring external transaction. */
public record RecurringTransaction(
        UUID id,
        AccountId accountId,
        Category category,
        TransactionKind kind,
        Money amount,
        LocalDate firstOccurrenceOn,
        RecurrenceFrequency frequency,
        TransactionDescription description) {

    public RecurringTransaction {
        Objects.requireNonNull(id, "id must not be null");
        Objects.requireNonNull(accountId, "accountId must not be null");
        Objects.requireNonNull(category, "category must not be null");
        Objects.requireNonNull(kind, "kind must not be null");
        Objects.requireNonNull(amount, "amount must not be null");
        Objects.requireNonNull(firstOccurrenceOn, "firstOccurrenceOn must not be null");
        Objects.requireNonNull(frequency, "frequency must not be null");
        Objects.requireNonNull(description, "description must not be null");
        if (kind.requiredCategoryType() != category.type()) {
            throw new CategoryTypeMismatchException(kind, category.type());
        }
        if (!amount.isPositive()) {
            throw new InvalidTransactionAmountException();
        }
    }

    /** Returns the date of a zero-based occurrence, always measured from the first date. */
    public LocalDate occurrenceOn(long index) {
        if (index < 0) {
            throw new IllegalArgumentException("Occurrence index must not be negative");
        }
        return switch (frequency) {
            case WEEKLY -> firstOccurrenceOn.plusWeeks(index);
            case MONTHLY -> firstOccurrenceOn.plusMonths(index);
            case YEARLY -> firstOccurrenceOn.plusYears(index);
        };
    }

    @Override
    public String toString() {
        return "RecurringTransaction[id=%s]".formatted(id);
    }
}
