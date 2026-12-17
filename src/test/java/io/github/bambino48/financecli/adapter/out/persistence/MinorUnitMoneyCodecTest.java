package io.github.bambino48.financecli.adapter.out.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import io.github.bambino48.financecli.adapter.out.persistence.exception.MonetaryStorageCapacityException;
import io.github.bambino48.financecli.adapter.out.persistence.exception.StoredCurrencyMetadataException;
import io.github.bambino48.financecli.domain.model.Money;
import java.math.BigDecimal;
import java.util.Currency;
import java.util.random.RandomGenerator;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

class MinorUnitMoneyCodecTest {

    private final MinorUnitMoneyCodec codec = new MinorUnitMoneyCodec();

    @ParameterizedTest
    @MethodSource("exactValues")
    void encodesAndDecodesExactMinorUnits(String amount, String currencyCode, long expectedMinorUnits) {
        Money money = Money.of(amount, currencyCode);
        Currency currency = money.currency();

        long encoded = codec.encode(money);
        Money decoded = codec.decode(encoded, currency, currency.getDefaultFractionDigits());

        assertThat(encoded).isEqualTo(expectedMinorUnits);
        assertThat(decoded).isEqualTo(money);
    }

    @Test
    void preservesBothSignedLongBoundaries() {
        Currency eur = Currency.getInstance("EUR");

        assertThat(codec.encode(codec.decode(Long.MAX_VALUE, eur, 2))).isEqualTo(Long.MAX_VALUE);
        assertThat(codec.encode(codec.decode(Long.MIN_VALUE, eur, 2))).isEqualTo(Long.MIN_VALUE);
    }

    @Test
    void rejectsAValueAboveSignedLongCapacityWithoutExposingIt() {
        Money tooLarge = new Money(new BigDecimal("92233720368547758.08"), Currency.getInstance("EUR"));

        assertThatExceptionOfType(MonetaryStorageCapacityException.class)
                .isThrownBy(() -> codec.encode(tooLarge))
                .withMessage("Monetary value exceeds signed 64-bit minor-unit capacity for EUR")
                .withCauseInstanceOf(ArithmeticException.class);
    }

    @ParameterizedTest
    @ValueSource(ints = {-1, 0, 3, 10})
    void rejectsInvalidOrMismatchedStoredFractionDigits(int storedFractionDigits) {
        Currency eur = Currency.getInstance("EUR");

        assertThatExceptionOfType(StoredCurrencyMetadataException.class)
                .isThrownBy(() -> codec.decode(100L, eur, storedFractionDigits))
                .withMessage(
                        "Stored fraction digits %d do not match supported metadata 2 for EUR", storedFractionDigits);
    }

    @Test
    void rejectsNullArguments() {
        assertThatNullPointerException().isThrownBy(() -> codec.encode(null)).withMessage("money must not be null");
        assertThatNullPointerException()
                .isThrownBy(() -> codec.decode(0L, null, 2))
                .withMessage("currency must not be null");
    }

    @Test
    void roundTripsDeterministicGeneratedMinorUnits() {
        RandomGenerator random = RandomGenerator.of("L64X128MixRandom");
        Currency[] currencies = {Currency.getInstance("XOF"), Currency.getInstance("EUR"), Currency.getInstance("KWD")};

        for (int index = 0; index < 10_000; index++) {
            long minorUnits = random.nextLong();
            Currency currency = currencies[index % currencies.length];

            Money decoded = codec.decode(minorUnits, currency, currency.getDefaultFractionDigits());

            assertThat(codec.encode(decoded)).isEqualTo(minorUnits);
        }
    }

    private static Stream<Arguments> exactValues() {
        return Stream.of(
                Arguments.of("2500", "XOF", 2500L),
                Arguments.of("19.99", "EUR", 1999L),
                Arguments.of("-3.45", "USD", -345L),
                Arguments.of("1.234", "KWD", 1234L));
    }
}
