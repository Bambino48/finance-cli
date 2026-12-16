package io.github.bambino48.financecli.domain.model.exception;

import java.util.Currency;

/** Raised when Java does not define fraction digits for a currency code. */
public final class UnsupportedCurrencyException extends IllegalArgumentException {

    public UnsupportedCurrencyException(Currency currency) {
        super("Currency %s has no supported fraction-digit policy".formatted(currency.getCurrencyCode()));
    }
}
