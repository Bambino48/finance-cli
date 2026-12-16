package io.github.bambino48.financecli.domain.model;

import io.github.bambino48.financecli.domain.model.exception.InvalidTransactionDescriptionException;
import java.util.Objects;

/** Optional, bounded and terminal-safe transaction description. */
public record TransactionDescription(String value) {

    private static final int MAX_CODE_POINTS = 500;
    private static final TransactionDescription EMPTY = new TransactionDescription("");

    public TransactionDescription {
        Objects.requireNonNull(value, "value must not be null");
        value = value.strip();
        if (value.codePointCount(0, value.length()) > MAX_CODE_POINTS) {
            throw new InvalidTransactionDescriptionException("must contain at most 500 Unicode characters");
        }
        if (value.codePoints().anyMatch(Character::isISOControl)) {
            throw new InvalidTransactionDescriptionException("must not contain control characters");
        }
    }

    public static TransactionDescription empty() {
        return EMPTY;
    }

    public boolean isEmpty() {
        return value.isEmpty();
    }

    @Override
    public String toString() {
        return "TransactionDescription[present=%s]".formatted(!isEmpty());
    }
}
