package io.github.bambino48.financecli.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.bambino48.financecli.domain.model.exception.CurrencyMismatchException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Currency;
import org.junit.jupiter.api.Test;

class ExchangeRateTest {
    private static final Currency USD = Currency.getInstance("USD");
    private static final Currency KWD = Currency.getInstance("KWD");

    @Test
    void roundsOnceToTheTargetPrecision() {
        var quote = new ExchangeRate(USD, KWD, new BigDecimal("0.12345"));
        assertThat(quote.convert(Money.of("1.01", "USD"), RoundingMode.HALF_UP)).isEqualTo(Money.of("0.125", "KWD"));
        assertThat(quote.convert(Money.of("1.01", "USD"), RoundingMode.DOWN)).isEqualTo(Money.of("0.124", "KWD"));
    }

    @Test
    void rejectsInvalidQuotesAndMismatchedAmounts() {
        assertThatIllegalArgumentException().isThrownBy(() -> new ExchangeRate(USD, USD, BigDecimal.ONE));
        assertThatIllegalArgumentException().isThrownBy(() -> new ExchangeRate(USD, KWD, BigDecimal.ZERO));
        var quote = new ExchangeRate(USD, KWD, BigDecimal.ONE);
        assertThatThrownBy(() -> quote.convert(Money.of("1", "KWD"), RoundingMode.DOWN))
                .isInstanceOf(CurrencyMismatchException.class);
    }
}
