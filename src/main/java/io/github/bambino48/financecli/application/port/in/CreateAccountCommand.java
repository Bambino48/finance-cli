package io.github.bambino48.financecli.application.port.in;

import io.github.bambino48.financecli.domain.model.AccountName;
import java.util.Currency;
import java.util.Objects;

/** Validated input for account creation. */
public record CreateAccountCommand(AccountName name, Currency currency) {

    public CreateAccountCommand {
        Objects.requireNonNull(name, "name must not be null");
        Objects.requireNonNull(currency, "currency must not be null");
    }
}
