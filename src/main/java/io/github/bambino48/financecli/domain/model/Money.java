package io.github.bambino48.financecli.domain.model;

import io.github.bambino48.financecli.domain.model.exception.CurrencyMismatchException;
import io.github.bambino48.financecli.domain.model.exception.InvalidMonetaryAmountException;
import io.github.bambino48.financecli.domain.model.exception.UnsupportedCurrencyException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Currency;
import java.util.Objects;

/** An immutable, exact monetary amount in one ISO 4217 currency. */
public record Money(BigDecimal amount, Currency currency) {

    /**
     * Creates a canonical monetary value.
     *
     * @param amount exact decimal amount
     * @param currency ISO 4217 currency
     * @throws NullPointerException when an argument is {@code null}
     * @throws UnsupportedCurrencyException when the currency has no defined fraction digits
     * @throws InvalidMonetaryAmountException when canonicalization would require rounding
     */
    public Money {
        Objects.requireNonNull(amount, "amount must not be null");
        Objects.requireNonNull(currency, "currency must not be null");

        int fractionDigits = currency.getDefaultFractionDigits();
        if (fractionDigits < 0) {
            throw new UnsupportedCurrencyException(currency);
        }

        try {
            amount = amount.setScale(fractionDigits, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException exception) {
            throw new InvalidMonetaryAmountException(currency, exception);
        }
    }

    /** Creates money from decimal and ISO currency-code strings. */
    public static Money of(String amount, String currencyCode) {
        Objects.requireNonNull(amount, "amount must not be null");
        Objects.requireNonNull(currencyCode, "currencyCode must not be null");
        return new Money(new BigDecimal(amount), Currency.getInstance(currencyCode));
    }

    /** Creates a canonical zero value for a currency. */
    public static Money zero(Currency currency) {
        return new Money(BigDecimal.ZERO, currency);
    }

    /** Adds another amount in the same currency. */
    public Money add(Money other) {
        requireSameCurrency(other);
        return new Money(amount.add(other.amount), currency);
    }

    /** Subtracts another amount in the same currency. */
    public Money subtract(Money other) {
        requireSameCurrency(other);
        return new Money(amount.subtract(other.amount), currency);
    }

    /** Multiplies this value using an explicit rounding policy. */
    public Money multiply(BigDecimal factor, RoundingMode roundingMode) {
        Objects.requireNonNull(factor, "factor must not be null");
        Objects.requireNonNull(roundingMode, "roundingMode must not be null");
        int fractionDigits = currency.getDefaultFractionDigits();
        BigDecimal result = amount.multiply(factor).setScale(fractionDigits, roundingMode);
        return new Money(result, currency);
    }

    /** Returns this amount with its sign reversed. */
    public Money negate() {
        return new Money(amount.negate(), currency);
    }

    /** Returns the non-negative magnitude of this amount. */
    public Money abs() {
        return amount.signum() < 0 ? negate() : this;
    }

    public boolean isZero() {
        return amount.signum() == 0;
    }

    public boolean isPositive() {
        return amount.signum() > 0;
    }

    public boolean isNegative() {
        return amount.signum() < 0;
    }

    /** Compares amounts after verifying that their currencies match. */
    public int compareAmount(Money other) {
        requireSameCurrency(other);
        return amount.compareTo(other.amount);
    }

    /** Avoids accidental disclosure of monetary values in diagnostic output. */
    @Override
    public String toString() {
        return "Money[currency=%s]".formatted(currency.getCurrencyCode());
    }

    private void requireSameCurrency(Money other) {
        Objects.requireNonNull(other, "other must not be null");
        if (!currency.equals(other.currency)) {
            throw new CurrencyMismatchException(currency, other.currency);
        }
    }
}
