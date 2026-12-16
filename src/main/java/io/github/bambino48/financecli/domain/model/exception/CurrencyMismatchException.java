package io.github.bambino48.financecli.domain.model.exception;

import java.util.Currency;

/** Raised when an operation attempts to combine different currencies implicitly. */
public final class CurrencyMismatchException extends IllegalArgumentException {

    public CurrencyMismatchException(Currency expected, Currency actual) {
        super("Currency mismatch: expected %s but was %s"
                .formatted(expected.getCurrencyCode(), actual.getCurrencyCode()));
    }
}
