package io.github.bambino48.financecli.adapter.out.persistence.exception;

/** Redacted failure raised when the persistence adapter cannot complete a database operation. */
public final class PersistenceAccessException extends RuntimeException {
    public PersistenceAccessException(Throwable cause) {
        super("PostgreSQL persistence operation failed", cause);
    }
}
