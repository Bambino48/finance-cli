package io.github.bambino48.financecli.application.exception;

/** Raised when normalized account-name uniqueness rejects creation. */
public final class AccountAlreadyExistsException extends IllegalStateException {

    public AccountAlreadyExistsException() {
        super("An account with the requested name already exists");
    }
}
