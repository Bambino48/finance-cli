package io.github.bambino48.financecli.domain.model;

import java.util.Objects;
import java.util.UUID;

/** Strongly typed identifier for an internal transfer. */
public record TransferId(UUID value) {

    public TransferId {
        Objects.requireNonNull(value, "value must not be null");
    }

    public static TransferId from(String value) {
        Objects.requireNonNull(value, "value must not be null");
        return new TransferId(UUID.fromString(value));
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
