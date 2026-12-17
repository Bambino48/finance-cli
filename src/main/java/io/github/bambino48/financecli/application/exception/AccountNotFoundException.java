package io.github.bambino48.financecli.application.exception;

/** Raised when a requested account is unavailable. */
public final class AccountNotFoundException extends IllegalArgumentException {

    public AccountNotFoundException() {
        super("The requested account was not found");
    }
}
