package io.github.bambino48.financecli.domain.model.exception;

import io.github.bambino48.financecli.domain.model.AccountId;

/** Raised when a transfer uses the same source and destination account. */
public final class SameAccountTransferException extends IllegalArgumentException {

    public SameAccountTransferException(AccountId accountId) {
        super("Transfer source and destination must differ: " + accountId);
    }
}
