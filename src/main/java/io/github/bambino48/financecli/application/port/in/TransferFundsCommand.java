package io.github.bambino48.financecli.application.port.in;

import io.github.bambino48.financecli.domain.model.AccountId;
import io.github.bambino48.financecli.domain.model.Money;
import io.github.bambino48.financecli.domain.model.TransactionDescription;
import io.github.bambino48.financecli.domain.model.Transfer;
import java.time.LocalDate;
import java.util.Objects;

/** Validated application input for an atomic internal transfer. */
public record TransferFundsCommand(
        AccountId sourceAccountId,
        AccountId destinationAccountId,
        Money amount,
        LocalDate occurredOn,
        TransactionDescription description,
        Transfer.Conversion conversion) {

    public TransferFundsCommand(
            AccountId sourceAccountId,
            AccountId destinationAccountId,
            Money amount,
            LocalDate occurredOn,
            TransactionDescription description) {
        this(sourceAccountId, destinationAccountId, amount, occurredOn, description, null);
    }

    public TransferFundsCommand {
        Objects.requireNonNull(sourceAccountId, "sourceAccountId must not be null");
        Objects.requireNonNull(destinationAccountId, "destinationAccountId must not be null");
        Objects.requireNonNull(amount, "amount must not be null");
        Objects.requireNonNull(occurredOn, "occurredOn must not be null");
        Objects.requireNonNull(description, "description must not be null");
    }
}
