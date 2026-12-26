package io.github.bambino48.financecli.domain.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.Currency;
import java.util.Random;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class MoneyPropertiesTest {

    private static final int SAMPLE_SIZE = 10_000;
    private static final long SEED = 0x46494E414E43454CL;

    @ParameterizedTest
    @ValueSource(strings = {"XOF", "EUR", "KWD"})
    void addingThenSubtractingAnyGeneratedAmountRestoresTheOriginalValue(String code) {
        Currency currency = Currency.getInstance(code);
        Random random = new Random(SEED);

        for (int index = 0; index < SAMPLE_SIZE; index++) {
            Money initial = amount(random.nextLong(), currency);
            Money change = amount(random.nextLong(), currency);

            assertThat(initial.add(change).subtract(change))
                    .as("currency=%s seed=%x sample=%d", code, SEED, index)
                    .isEqualTo(initial);
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"XOF", "EUR", "KWD"})
    void additionIsCommutativeForGeneratedAmountsInOneCurrency(String code) {
        Currency currency = Currency.getInstance(code);
        Random random = new Random(SEED);

        for (int index = 0; index < SAMPLE_SIZE; index++) {
            Money left = amount(random.nextLong(), currency);
            Money right = amount(random.nextLong(), currency);

            assertThat(left.add(right))
                    .as("currency=%s seed=%x sample=%d", code, SEED, index)
                    .isEqualTo(right.add(left));
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"XOF", "EUR", "KWD"})
    void negationIsAnInvolutionForGeneratedAmounts(String code) {
        Currency currency = Currency.getInstance(code);
        Random random = new Random(SEED);

        for (int index = 0; index < SAMPLE_SIZE; index++) {
            Money value = amount(random.nextLong(), currency);

            assertThat(value.negate().negate())
                    .as("currency=%s seed=%x sample=%d", code, SEED, index)
                    .isEqualTo(value);
        }
    }

    private static Money amount(long minorUnits, Currency currency) {
        return new Money(BigDecimal.valueOf(minorUnits, currency.getDefaultFractionDigits()), currency);
    }
}
