package io.github.bambino48.financecli.domain.model.exception;

import java.math.BigDecimal;
import java.util.Currency;

/** Raised when an amount cannot be represented exactly in its currency. */
public final class InvalidMonetaryAmountException extends IllegalArgumentException {

    public InvalidMonetaryAmountException(BigDecimal amount, Currency currency, ArithmeticException cause) {
        super(
                "Amount %s cannot be represented exactly in %s with %d fraction digits"
                        .formatted(
                                amount.toPlainString(),
                                currency.getCurrencyCode(),
                                currency.getDefaultFractionDigits()),
                cause);
    }
}
