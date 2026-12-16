package io.github.bambino48.financecli.domain.model.exception;

import io.github.bambino48.financecli.domain.model.AccountId;

/** Raised when a transaction is applied to an account other than its target. */
public final class AccountMismatchException extends IllegalArgumentException {

    public AccountMismatchException(AccountId expected, AccountId actual) {
        super("Account mismatch: expected %s but was %s".formatted(expected, actual));
    }
}
