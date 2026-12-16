package io.github.bambino48.financecli.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import io.github.bambino48.financecli.domain.model.exception.CurrencyMismatchException;
import io.github.bambino48.financecli.domain.model.exception.InvalidMonetaryAmountException;
import io.github.bambino48.financecli.domain.model.exception.UnsupportedCurrencyException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Currency;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class MoneyTest {

    private static final Currency EUR = Currency.getInstance("EUR");
    private static final Currency USD = Currency.getInstance("USD");
    private static final Currency XOF = Currency.getInstance("XOF");

    @ParameterizedTest
    @MethodSource("canonicalAmounts")
    void canonicalizesAmountsUsingCurrencyFractionDigits(String input, String currencyCode, String expected) {
        Money money = Money.of(input, currencyCode);

        assertThat(money.amount()).isEqualByComparingTo(expected);
        assertThat(money.amount().scale()).isEqualTo(money.currency().getDefaultFractionDigits());
        assertThat(money.currency().getCurrencyCode()).isEqualTo(currencyCode);
    }

    private static Stream<Arguments> canonicalAmounts() {
        return Stream.of(
                Arguments.of("2500", "XOF", "2500"),
                Arguments.of("2500.00", "XOF", "2500"),
                Arguments.of("12.3", "EUR", "12.30"),
                Arguments.of("-4.25", "USD", "-4.25"),
                Arguments.of("0", "GBP", "0.00"));
    }

    @Test
    void rejectsAmountThatWouldRequireRounding() {
        assertThatExceptionOfType(InvalidMonetaryAmountException.class)
                .isThrownBy(() -> Money.of("2500.50", "XOF"))
                .withMessage("Amount cannot be represented exactly in XOF with 0 fraction digits")
                .withCauseInstanceOf(ArithmeticException.class);
    }

    @Test
    void rejectsCurrencyWithoutFractionDigitPolicy() {
        Currency noCurrency = Currency.getInstance("XXX");

        assertThatExceptionOfType(UnsupportedCurrencyException.class)
                .isThrownBy(() -> Money.zero(noCurrency))
                .withMessage("Currency XXX has no supported fraction-digit policy");
    }

    @Test
    void rejectsNullConstructorArguments() {
        assertThatNullPointerException().isThrownBy(() -> new Money(null, EUR)).withMessage("amount must not be null");
        assertThatNullPointerException()
                .isThrownBy(() -> new Money(BigDecimal.ONE, null))
                .withMessage("currency must not be null");
        assertThatNullPointerException().isThrownBy(() -> Money.of(null, "EUR")).withMessage("amount must not be null");
        assertThatNullPointerException()
                .isThrownBy(() -> Money.of("1", null))
                .withMessage("currencyCode must not be null");
    }

    @Test
    void addsAndSubtractsAmountsInTheSameCurrency() {
        Money initial = Money.of("10.25", "EUR");
        Money change = Money.of("2.75", "EUR");

        assertThat(initial.add(change)).isEqualTo(Money.of("13.00", "EUR"));
        assertThat(initial.subtract(change)).isEqualTo(Money.of("7.50", "EUR"));
    }

    @Test
    void rejectsImplicitCrossCurrencyArithmeticAndComparison() {
        Money euros = Money.of("10", "EUR");
        Money dollars = Money.of("10", "USD");

        assertThatExceptionOfType(CurrencyMismatchException.class)
                .isThrownBy(() -> euros.add(dollars))
                .withMessage("Currency mismatch: expected EUR but was USD");
        assertThatExceptionOfType(CurrencyMismatchException.class).isThrownBy(() -> euros.subtract(dollars));
        assertThatExceptionOfType(CurrencyMismatchException.class).isThrownBy(() -> euros.compareAmount(dollars));
    }

    @Test
    void rejectsNullOperand() {
        Money money = Money.zero(EUR);

        assertThatNullPointerException().isThrownBy(() -> money.add(null)).withMessage("other must not be null");
    }

    @Test
    void multipliesUsingTheExplicitRoundingPolicy() {
        Money amount = Money.of("10.00", "EUR");

        assertThat(amount.multiply(new BigDecimal("0.3331"), RoundingMode.DOWN)).isEqualTo(Money.of("3.33", "EUR"));
        assertThat(amount.multiply(new BigDecimal("0.3331"), RoundingMode.UP)).isEqualTo(Money.of("3.34", "EUR"));
    }

    @Test
    void rejectsNullMultiplicationArguments() {
        Money money = Money.zero(EUR);

        assertThatNullPointerException()
                .isThrownBy(() -> money.multiply(null, RoundingMode.HALF_EVEN))
                .withMessage("factor must not be null");
        assertThatNullPointerException()
                .isThrownBy(() -> money.multiply(BigDecimal.ONE, null))
                .withMessage("roundingMode must not be null");
    }

    @Test
    void exposesSignAndMagnitudeWithoutLosingCurrency() {
        Money negative = Money.of("-5.25", "EUR");
        Money zero = Money.zero(EUR);
        Money positive = Money.of("5.25", "EUR");

        assertThat(negative.isNegative()).isTrue();
        assertThat(negative.isPositive()).isFalse();
        assertThat(negative.isZero()).isFalse();
        assertThat(negative.abs()).isEqualTo(positive);
        assertThat(positive.isPositive()).isTrue();
        assertThat(positive.isNegative()).isFalse();
        assertThat(positive.abs()).isSameAs(positive);
        assertThat(zero.isZero()).isTrue();
        assertThat(zero.isPositive()).isFalse();
        assertThat(zero.isNegative()).isFalse();
        assertThat(positive.negate()).isEqualTo(negative);
    }

    @Test
    void comparesAmountsInTheSameCurrency() {
        Money lower = Money.of("1.00", "EUR");
        Money equal = Money.of("1", "EUR");
        Money higher = Money.of("2.00", "EUR");

        assertThat(lower.compareAmount(equal)).isZero();
        assertThat(lower.compareAmount(higher)).isNegative();
        assertThat(higher.compareAmount(lower)).isPositive();
    }

    @Test
    void supportsVeryLargeExactValues() {
        Money large = Money.of("999999999999999999999999999999999999.99", "EUR");

        assertThat(large.add(Money.of("0.01", "EUR")))
                .isEqualTo(Money.of("1000000000000000000000000000000000000.00", "EUR"));
    }

    @Test
    void preservesValueEqualityAfterCanonicalization() {
        Money first = new Money(new BigDecimal("1.0"), EUR);
        Money second = new Money(new BigDecimal("1.00"), EUR);

        assertThat(first).isEqualTo(second).hasSameHashCodeAs(second);
    }

    @Test
    void diagnosticTextDoesNotExposeAmount() {
        assertThat(Money.of("987654.32", "EUR")).hasToString("Money[currency=EUR]");
    }
}
