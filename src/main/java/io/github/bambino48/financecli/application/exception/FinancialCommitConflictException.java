package io.github.bambino48.financecli.application.exception;

/** Raised when optimistic or history-identifier conflict prevents an atomic financial commit. */
public final class FinancialCommitConflictException extends IllegalStateException {

    public FinancialCommitConflictException() {
        super("The financial operation conflicted with a concurrent or duplicate update");
    }
}
