package io.github.bambino48.financecli.domain.model;

import io.github.bambino48.financecli.domain.model.exception.CurrencyMismatchException;
import io.github.bambino48.financecli.domain.model.exception.InvalidTransactionAmountException;
import io.github.bambino48.financecli.domain.model.exception.SameAccountTransferException;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;

/** An immutable movement between two user accounts. */
public final class Transfer {

    private final TransferId id;
    private final AccountId sourceAccountId;
    private final AccountId destinationAccountId;
    private final Money amount;
    private final Money destinationAmount;
    private final Conversion conversion;

    /** The explicit exchange quote and rounding retained for accounting and audit. */
    public record Conversion(ExchangeRate rate, RoundingMode rounding) {
        public Conversion {
            Objects.requireNonNull(rate, "rate must not be null");
            Objects.requireNonNull(rounding, "rounding must not be null");
        }
    }

    private final LocalDate occurredOn;
    private final Instant recordedAt;
    private final TransactionDescription description;

    private Transfer(
            TransferId id,
            AccountId sourceAccountId,
            AccountId destinationAccountId,
            Money amount,
            Money destinationAmount,
            Conversion conversion,
            LocalDate occurredOn,
            Instant recordedAt,
            TransactionDescription description) {
        this.id = id;
        this.sourceAccountId = sourceAccountId;
        this.destinationAccountId = destinationAccountId;
        this.amount = amount;
        this.destinationAmount = destinationAmount;
        this.conversion = conversion;
        this.occurredOn = occurredOn;
        this.recordedAt = recordedAt;
        this.description = description;
    }

    /**
     * Validates and computes both sides of a transfer before exposing either updated account.
     *
     * <p>Persistence adapters must store the returned transfer and both account effects in one transaction.
     */
    public static TransferResult execute(
            TransferId id,
            Account source,
            Account destination,
            Money amount,
            LocalDate occurredOn,
            Instant recordedAt,
            TransactionDescription description) {
        return execute(id, source, destination, amount, occurredOn, recordedAt, description, null);
    }

    public static TransferResult execute(
            TransferId id,
            Account source,
            Account destination,
            Money amount,
            LocalDate occurredOn,
            Instant recordedAt,
            TransactionDescription description,
            Conversion conversion) {
        Objects.requireNonNull(id, "id must not be null");
        Objects.requireNonNull(source, "source must not be null");
        Objects.requireNonNull(destination, "destination must not be null");
        Objects.requireNonNull(amount, "amount must not be null");
        Objects.requireNonNull(occurredOn, "occurredOn must not be null");
        Objects.requireNonNull(recordedAt, "recordedAt must not be null");
        Objects.requireNonNull(description, "description must not be null");

        if (source.id().equals(destination.id())) {
            throw new SameAccountTransferException(source.id());
        }
        if (!source.currency().equals(amount.currency())) {
            throw new CurrencyMismatchException(source.currency(), amount.currency());
        }
        if (!amount.isPositive()) {
            throw new InvalidTransactionAmountException();
        }

        Money credited = amount;
        if (conversion == null) {
            if (!source.currency().equals(destination.currency())) {
                throw new CurrencyMismatchException(source.currency(), destination.currency());
            }
        } else {
            if (!destination.currency().equals(conversion.rate().target())) {
                throw new CurrencyMismatchException(
                        destination.currency(), conversion.rate().target());
            }
            credited = conversion.rate().convert(amount, conversion.rounding());
            if (!credited.isPositive()) {
                throw new InvalidTransactionAmountException();
            }
        }

        Account updatedSource = source.debit(amount);
        Account updatedDestination = destination.credit(credited);
        Transfer transfer = new Transfer(
                id, source.id(), destination.id(), amount, credited, conversion, occurredOn, recordedAt, description);
        return new TransferResult(transfer, updatedSource, updatedDestination);
    }

    public TransferId id() {
        return id;
    }

    public AccountId sourceAccountId() {
        return sourceAccountId;
    }

    public AccountId destinationAccountId() {
        return destinationAccountId;
    }

    public Money amount() {
        return amount;
    }

    public Money destinationAmount() {
        return destinationAmount;
    }

    public Conversion conversion() {
        return conversion;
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
        return "Transfer[id=%s, source=%s, destination=%s]".formatted(id, sourceAccountId, destinationAccountId);
    }
}
