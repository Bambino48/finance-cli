package io.github.bambino48.financecli.domain.model.exception;

/** Raised when an account or category name violates a domain constraint. */
public final class InvalidDomainNameException extends IllegalArgumentException {

    public InvalidDomainNameException(String subject, String reason) {
        super("Invalid %s name: %s".formatted(subject, reason));
    }
}
