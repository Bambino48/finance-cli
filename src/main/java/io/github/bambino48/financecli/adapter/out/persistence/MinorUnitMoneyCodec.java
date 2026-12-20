package io.github.bambino48.financecli.adapter.out.persistence;

import io.github.bambino48.financecli.adapter.out.persistence.exception.MonetaryStorageCapacityException;
import io.github.bambino48.financecli.adapter.out.persistence.exception.StoredCurrencyMetadataException;
import io.github.bambino48.financecli.domain.model.Money;
import java.math.BigDecimal;
import java.util.Currency;
import java.util.Objects;

/** Converts exact domain money to and from signed 64-bit currency minor units. */
public final class MinorUnitMoneyCodec {

    private static final int MAX_SUPPORTED_FRACTION_DIGITS = 9;

    /** Encodes a canonical monetary amount without rounding. */
    public long encode(Money money) {
        Objects.requireNonNull(money, "money must not be null");
        int fractionDigits = money.currency().getDefaultFractionDigits();
        try {
            return money.amount().movePointRight(fractionDigits).longValueExact();
        } catch (ArithmeticException exception) {
            throw new MonetaryStorageCapacityException(money.currency(), exception);
        }
    }

    /** Reconstructs canonical money after verifying the stored currency metadata. */
    public Money decode(long minorUnits, Currency currency, int storedFractionDigits) {
        return decodeAggregate(BigDecimal.valueOf(minorUnits), currency, storedFractionDigits);
    }

    /** Decodes a sum of stored minor units that can exceed the range of one stored amount. */
    public Money decodeAggregate(BigDecimal minorUnits, Currency currency, int storedFractionDigits) {
        Objects.requireNonNull(currency, "currency must not be null");
        int expectedFractionDigits = currency.getDefaultFractionDigits();
        if (storedFractionDigits < 0
                || storedFractionDigits > MAX_SUPPORTED_FRACTION_DIGITS
                || storedFractionDigits != expectedFractionDigits) {
            throw new StoredCurrencyMetadataException(currency, storedFractionDigits, expectedFractionDigits);
        }
        return new Money(minorUnits.movePointLeft(storedFractionDigits), currency);
    }
}
