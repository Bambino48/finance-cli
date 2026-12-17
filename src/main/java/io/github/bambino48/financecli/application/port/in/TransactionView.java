package io.github.bambino48.financecli.application.port.in;

import io.github.bambino48.financecli.domain.model.AccountId;
import io.github.bambino48.financecli.domain.model.CategoryId;
import io.github.bambino48.financecli.domain.model.Money;
import io.github.bambino48.financecli.domain.model.Transaction;
import io.github.bambino48.financecli.domain.model.TransactionDescription;
import io.github.bambino48.financecli.domain.model.TransactionKind;
import io.github.bambino48.financecli.domain.model.Transfer;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** One account-specific history entry with explicit external or transfer classification. */
public record TransactionView(
        UUID id,
        AccountId accountId,
        Money amount,
        TransactionEntryKind kind,
        Optional<CategoryId> categoryId,
        LocalDate occurredOn,
        Instant recordedAt,
        TransactionDescription description) {

    public TransactionView {
        Objects.requireNonNull(id, "id must not be null");
        Objects.requireNonNull(accountId, "accountId must not be null");
        Objects.requireNonNull(amount, "amount must not be null");
        Objects.requireNonNull(kind, "kind must not be null");
        Objects.requireNonNull(categoryId, "categoryId must not be null");
        Objects.requireNonNull(occurredOn, "occurredOn must not be null");
        Objects.requireNonNull(recordedAt, "recordedAt must not be null");
        Objects.requireNonNull(description, "description must not be null");
        boolean external = kind == TransactionEntryKind.INCOME || kind == TransactionEntryKind.EXPENSE;
        if (external != categoryId.isPresent()) {
            throw new IllegalArgumentException("external entries require a category and transfer entries forbid one");
        }
    }

    public static TransactionView external(Transaction transaction) {
        Objects.requireNonNull(transaction, "transaction must not be null");
        TransactionEntryKind kind = transaction.kind() == TransactionKind.INCOME
                ? TransactionEntryKind.INCOME
                : TransactionEntryKind.EXPENSE;
        return new TransactionView(
                transaction.id().value(),
                transaction.accountId(),
                transaction.amount(),
                kind,
                Optional.of(transaction.categoryId()),
                transaction.occurredOn(),
                transaction.recordedAt(),
                transaction.description());
    }

    public static TransactionView transferIn(Transfer transfer) {
        Objects.requireNonNull(transfer, "transfer must not be null");
        return transfer(transfer, transfer.destinationAccountId(), TransactionEntryKind.TRANSFER_IN);
    }

    public static TransactionView transferOut(Transfer transfer) {
        Objects.requireNonNull(transfer, "transfer must not be null");
        return transfer(transfer, transfer.sourceAccountId(), TransactionEntryKind.TRANSFER_OUT);
    }

    private static TransactionView transfer(Transfer transfer, AccountId accountId, TransactionEntryKind kind) {
        return new TransactionView(
                transfer.id().value(),
                accountId,
                transfer.amount(),
                kind,
                Optional.empty(),
                transfer.occurredOn(),
                transfer.recordedAt(),
                transfer.description());
    }
}
