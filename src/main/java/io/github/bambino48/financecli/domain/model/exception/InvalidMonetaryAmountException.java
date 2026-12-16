package io.github.bambino48.financecli.domain.model.exception;

import java.util.Currency;

/** Raised when an amount cannot be represented exactly in its currency. */
public final class InvalidMonetaryAmountException extends IllegalArgumentException {

    public InvalidMonetaryAmountException(Currency currency, ArithmeticException cause) {
        super(
                "Amount cannot be represented exactly in %s with %d fraction digits"
                        .formatted(currency.getCurrencyCode(), currency.getDefaultFractionDigits()),
                cause);
    }
}
