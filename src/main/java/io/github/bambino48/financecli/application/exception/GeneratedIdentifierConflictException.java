package io.github.bambino48.financecli.application.exception;

/** Raised when an injected identifier source produces an identifier that is already persisted. */
public final class GeneratedIdentifierConflictException extends IllegalStateException {

    public GeneratedIdentifierConflictException(String resourceType) {
        super("Generated identifier conflicts with an existing %s".formatted(resourceType));
    }
}
