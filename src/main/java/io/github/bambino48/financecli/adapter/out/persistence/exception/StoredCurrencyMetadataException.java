package io.github.bambino48.financecli.adapter.out.persistence.exception;

import java.util.Currency;

/** Raised when persisted fraction digits cannot be interpreted safely for a currency. */
public final class StoredCurrencyMetadataException extends IllegalStateException {

    public StoredCurrencyMetadataException(Currency currency, int storedFractionDigits, int expectedFractionDigits) {
        super("Stored fraction digits %d do not match supported metadata %d for %s"
                .formatted(storedFractionDigits, expectedFractionDigits, currency.getCurrencyCode()));
    }
}
