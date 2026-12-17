package io.github.bambino48.financecli.application.port.in;

import io.github.bambino48.financecli.domain.model.AccountId;
import io.github.bambino48.financecli.domain.model.CategoryId;
import io.github.bambino48.financecli.domain.model.Money;
import io.github.bambino48.financecli.domain.model.TransactionDescription;
import java.time.LocalDate;
import java.util.Objects;

/** Validated application input for recording an external expense. */
public record RecordExpenseCommand(
        AccountId accountId,
        Money amount,
        CategoryId categoryId,
        LocalDate occurredOn,
        TransactionDescription description) {

    public RecordExpenseCommand {
        Objects.requireNonNull(accountId, "accountId must not be null");
        Objects.requireNonNull(amount, "amount must not be null");
        Objects.requireNonNull(categoryId, "categoryId must not be null");
        Objects.requireNonNull(occurredOn, "occurredOn must not be null");
        Objects.requireNonNull(description, "description must not be null");
    }
}
