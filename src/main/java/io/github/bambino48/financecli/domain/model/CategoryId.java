package io.github.bambino48.financecli.domain.model;

import java.util.Objects;
import java.util.UUID;

/** Strongly typed identifier for a transaction category. */
public record CategoryId(UUID value) {

    public CategoryId {
        Objects.requireNonNull(value, "value must not be null");
    }

    public static CategoryId from(String value) {
        Objects.requireNonNull(value, "value must not be null");
        return new CategoryId(UUID.fromString(value));
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
