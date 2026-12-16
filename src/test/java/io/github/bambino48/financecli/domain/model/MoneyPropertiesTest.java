package io.github.bambino48.financecli.domain.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.Currency;
import java.util.Random;
import org.junit.jupiter.api.Test;

class MoneyPropertiesTest {

    private static final Currency EUR = Currency.getInstance("EUR");
    private static final int SAMPLE_SIZE = 10_000;
    private static final long SEED = 0x46494E414E43454CL;

    @Test
    void addingThenSubtractingAnyGeneratedAmountRestoresTheOriginalValue() {
        Random random = new Random(SEED);

        for (int index = 0; index < SAMPLE_SIZE; index++) {
            Money initial = euros(random.nextLong());
            Money change = euros(random.nextLong());

            assertThat(initial.add(change).subtract(change)).isEqualTo(initial);
        }
    }

    @Test
    void additionIsCommutativeForGeneratedAmountsInOneCurrency() {
        Random random = new Random(SEED);

        for (int index = 0; index < SAMPLE_SIZE; index++) {
            Money left = euros(random.nextLong());
            Money right = euros(random.nextLong());

            assertThat(left.add(right)).isEqualTo(right.add(left));
        }
    }

    @Test
    void negationIsAnInvolutionForGeneratedAmounts() {
        Random random = new Random(SEED);

        for (int index = 0; index < SAMPLE_SIZE; index++) {
            Money value = euros(random.nextLong());

            assertThat(value.negate().negate()).isEqualTo(value);
        }
    }

    private static Money euros(long minorUnits) {
        return new Money(BigDecimal.valueOf(minorUnits, EUR.getDefaultFractionDigits()), EUR);
    }
}
