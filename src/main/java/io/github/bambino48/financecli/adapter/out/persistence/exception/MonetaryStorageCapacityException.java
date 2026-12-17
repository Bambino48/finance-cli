package io.github.bambino48.financecli.adapter.out.persistence.exception;

import java.util.Currency;

/** Raised when an exact monetary value cannot fit in a signed 64-bit minor-unit column. */
public final class MonetaryStorageCapacityException extends IllegalArgumentException {

    public MonetaryStorageCapacityException(Currency currency, ArithmeticException cause) {
        super(
                "Monetary value exceeds signed 64-bit minor-unit capacity for %s".formatted(currency.getCurrencyCode()),
                cause);
    }
}
