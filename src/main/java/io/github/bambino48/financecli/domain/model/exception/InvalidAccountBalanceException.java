package io.github.bambino48.financecli.domain.model.exception;

import io.github.bambino48.financecli.domain.model.AccountId;

/** Raised when an account state would violate the no-overdraft policy. */
public final class InvalidAccountBalanceException extends IllegalArgumentException {

    public InvalidAccountBalanceException(AccountId accountId) {
        super("Account %s cannot have a negative balance".formatted(accountId));
    }
}
