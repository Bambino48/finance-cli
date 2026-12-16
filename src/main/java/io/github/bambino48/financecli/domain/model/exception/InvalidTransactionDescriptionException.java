package io.github.bambino48.financecli.domain.model.exception;

/** Raised when a transaction description violates its boundary rules. */
public final class InvalidTransactionDescriptionException extends IllegalArgumentException {

    public InvalidTransactionDescriptionException(String reason) {
        super("Invalid transaction description: " + reason);
    }
}
