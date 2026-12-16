package io.github.bambino48.financecli.domain.model;

import java.util.Objects;
import java.util.UUID;

/** Strongly typed identifier for an account. */
public record AccountId(UUID value) {

    public AccountId {
        Objects.requireNonNull(value, "value must not be null");
    }

    public static AccountId from(String value) {
        Objects.requireNonNull(value, "value must not be null");
        return new AccountId(UUID.fromString(value));
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
