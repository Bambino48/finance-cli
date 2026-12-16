package io.github.bambino48.financecli.domain.model.exception;

import io.github.bambino48.financecli.domain.model.AccountId;

/** Raised when a debit would make an account balance negative. */
public final class InsufficientFundsException extends IllegalArgumentException {

    public InsufficientFundsException(AccountId accountId) {
        super("Insufficient funds for account %s".formatted(accountId));
    }
}
