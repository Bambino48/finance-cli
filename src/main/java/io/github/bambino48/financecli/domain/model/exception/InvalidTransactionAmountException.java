package io.github.bambino48.financecli.domain.model.exception;

/** Raised when a credit or debit amount is not strictly positive. */
public final class InvalidTransactionAmountException extends IllegalArgumentException {

    public InvalidTransactionAmountException() {
        super("Transaction amount must be strictly positive");
    }
}
