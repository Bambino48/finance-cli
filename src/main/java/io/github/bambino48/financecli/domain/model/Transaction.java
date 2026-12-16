package io.github.bambino48.financecli.domain.model;

import io.github.bambino48.financecli.domain.model.exception.CategoryTypeMismatchException;
import io.github.bambino48.financecli.domain.model.exception.InvalidTransactionAmountException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;

/** An immutable posted external income or expense. */
public final class Transaction {

    private final TransactionId id;
    private final AccountId accountId;
    private final Money amount;
    private final TransactionKind kind;
    private final CategoryId categoryId;
    private final LocalDate occurredOn;
    private final Instant recordedAt;
    private final TransactionDescription description;

    private Transaction(
            TransactionId id,
            AccountId accountId,
            Money amount,
            TransactionKind kind,
            Category category,
            LocalDate occurredOn,
            Instant recordedAt,
            TransactionDescription description) {
        this.id = Objects.requireNonNull(id, "id must not be null");
        this.accountId = Objects.requireNonNull(accountId, "accountId must not be null");
        this.amount = requirePositive(amount);
        this.kind = Objects.requireNonNull(kind, "kind must not be null");
        Category validatedCategory = Objects.requireNonNull(category, "category must not be null");
        if (validatedCategory.type() != kind.requiredCategoryType()) {
            throw new CategoryTypeMismatchException(kind, validatedCategory.type());
        }
        this.categoryId = validatedCategory.id();
        this.occurredOn = Objects.requireNonNull(occurredOn, "occurredOn must not be null");
        this.recordedAt = Objects.requireNonNull(recordedAt, "recordedAt must not be null");
        this.description = Objects.requireNonNull(description, "description must not be null");
    }

    public static Transaction income(
            TransactionId id,
            AccountId accountId,
            Money amount,
            Category category,
            LocalDate occurredOn,
            Instant recordedAt,
            TransactionDescription description) {
        return new Transaction(
                id, accountId, amount, TransactionKind.INCOME, category, occurredOn, recordedAt, description);
    }

    public static Transaction expense(
            TransactionId id,
            AccountId accountId,
            Money amount,
            Category category,
            LocalDate occurredOn,
            Instant recordedAt,
            TransactionDescription description) {
        return new Transaction(
                id, accountId, amount, TransactionKind.EXPENSE, category, occurredOn, recordedAt, description);
    }

    public TransactionId id() {
        return id;
    }

    public AccountId accountId() {
        return accountId;
    }

    public Money amount() {
        return amount;
    }

    public TransactionKind kind() {
        return kind;
    }

    public CategoryId categoryId() {
        return categoryId;
    }

    public LocalDate occurredOn() {
        return occurredOn;
    }

    public Instant recordedAt() {
        return recordedAt;
    }

    public TransactionDescription description() {
        return description;
    }

    @Override
    public String toString() {
        return "Transaction[id=%s, kind=%s]".formatted(id, kind);
    }

    private static Money requirePositive(Money amount) {
        Objects.requireNonNull(amount, "amount must not be null");
        if (!amount.isPositive()) {
            throw new InvalidTransactionAmountException();
        }
        return amount;
    }
}
