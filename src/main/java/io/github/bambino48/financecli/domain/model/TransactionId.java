package io.github.bambino48.financecli.domain.model;

import java.util.Objects;
import java.util.UUID;

/** Strongly typed identifier for a financial transaction. */
public record TransactionId(UUID value) {

    public TransactionId {
        Objects.requireNonNull(value, "value must not be null");
    }

    public static TransactionId from(String value) {
        Objects.requireNonNull(value, "value must not be null");
        return new TransactionId(UUID.fromString(value));
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
