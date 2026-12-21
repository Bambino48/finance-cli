package io.github.bambino48.financecli.domain.model;

import io.github.bambino48.financecli.domain.model.exception.CurrencyMismatchException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Currency;
import java.util.Objects;

/** A quoted number of target currency units per one source unit. */
public record ExchangeRate(Currency source, Currency target, BigDecimal unitsPerSource) {
    public ExchangeRate {
        Money.zero(source);
        Money.zero(target);
        Objects.requireNonNull(unitsPerSource, "rate must not be null");
        if (source.equals(target) || unitsPerSource.signum() <= 0) {
            throw new IllegalArgumentException("An exchange rate requires distinct currencies and a positive quote");
        }
    }

    public Money convert(Money amount, RoundingMode rounding) {
        if (!source.equals(amount.currency())) {
            throw new CurrencyMismatchException(source, amount.currency());
        }
        var converted = amount.amount()
                .multiply(unitsPerSource)
                .setScale(
                        target.getDefaultFractionDigits(),
                        Objects.requireNonNull(rounding, "rounding must not be null"));
        return new Money(converted, target);
    }
}
