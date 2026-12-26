package io.github.bambino48.financecli.domain.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Currency;
import java.util.Random;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class TransferPropertiesTest {

    private static final AccountId SOURCE_ID = new AccountId(new UUID(1, 1));
    private static final AccountId DESTINATION_ID = new AccountId(new UUID(2, 2));
    private static final long SAME_CURRENCY_SEED = 0x5452414E53464552L;
    private static final long FX_SEED = 0x4658524F554E44L;
    private static final Currency XOF = Currency.getInstance("XOF");

    @Test
    void generatedTransfersPreserveTotalAssetsAndOriginalStates() {
        Random random = new Random(SAME_CURRENCY_SEED);

        for (int index = 0; index < 10_000; index++) {
            long sourceUnits = random.nextLong(1, 1_000_000_000L);
            long destinationUnits = random.nextLong(0, 1_000_000_000L);
            long transferUnits = random.nextLong(1, sourceUnits + 1);
            Account source = account(SOURCE_ID, "Source").credit(Money.of(Long.toString(sourceUnits), "XOF"));
            Account destination =
                    account(DESTINATION_ID, "Destination").credit(Money.of(Long.toString(destinationUnits), "XOF"));
            Money totalBefore = source.balance().add(destination.balance());

            TransferResult result = Transfer.execute(
                    new TransferId(new UUID(0, index)),
                    source,
                    destination,
                    Money.of(Long.toString(transferUnits), "XOF"),
                    LocalDate.of(2026, 1, 15),
                    Instant.parse("2026-01-15T10:15:30Z"),
                    TransactionDescription.empty());

            assertThat(result.source().balance().add(result.destination().balance()))
                    .as("seed=%x sample=%d", SAME_CURRENCY_SEED, index)
                    .isEqualTo(totalBefore);
            assertThat(source.balance()).isEqualTo(Money.of(Long.toString(sourceUnits), "XOF"));
            assertThat(destination.balance()).isEqualTo(Money.of(Long.toString(destinationUnits), "XOF"));
        }
    }

    @ParameterizedTest
    @CsvSource({"EUR, XOF", "XOF, KWD", "KWD, EUR"})
    void crossCurrencyTransfersRespectPrecisionAndTheHalfEvenRoundingBound(String from, String to) {
        var sourceCurrency = Currency.getInstance(from);
        var destinationCurrency = Currency.getInstance(to);
        int targetScale = destinationCurrency.getDefaultFractionDigits();
        var halfMinorUnit = BigDecimal.valueOf(5, targetScale + 1);
        var random = new Random(FX_SEED);
        for (int index = 0; index < 1_000; index++) {
            var amount = new Money(
                    BigDecimal.valueOf(random.nextLong(1_000, 1_000_000), sourceCurrency.getDefaultFractionDigits()),
                    sourceCurrency);
            var quote = BigDecimal.valueOf(random.nextLong(1_000, 20_001), 3);
            var source = Account.open(SOURCE_ID, new AccountName("Source"), sourceCurrency)
                    .credit(amount);
            var destination = Account.open(DESTINATION_ID, new AccountName("Destination"), destinationCurrency);
            var conversion = new Transfer.Conversion(
                    new ExchangeRate(sourceCurrency, destinationCurrency, quote), RoundingMode.HALF_EVEN);
            var result = Transfer.execute(
                    new TransferId(new UUID(0, index)),
                    source,
                    destination,
                    amount,
                    LocalDate.of(2026, 1, 15),
                    Instant.parse("2026-01-15T10:15:30Z"),
                    TransactionDescription.empty(),
                    conversion);
            var credited = result.transfer().destinationAmount();
            var distance =
                    credited.amount().subtract(amount.amount().multiply(quote)).abs();

            assertThat(distance)
                    .as("%s/%s seed=%x sample=%d", from, to, FX_SEED, index)
                    .isLessThanOrEqualTo(halfMinorUnit);
            if (distance.compareTo(halfMinorUnit) == 0) {
                assertThat(credited.amount().unscaledValue().testBit(0))
                        .as("half-even tie %s/%s seed=%x sample=%d", from, to, FX_SEED, index)
                        .isFalse();
            }
            assertThat(credited.currency()).isEqualTo(destinationCurrency);
            assertThat(credited.amount().scale()).isEqualTo(targetScale);
            assertThat(result.source().balance()).isEqualTo(Money.zero(sourceCurrency));
            assertThat(result.destination().balance()).isEqualTo(credited);
            assertThat(source.balance()).isEqualTo(amount);
            assertThat(destination.balance()).isEqualTo(Money.zero(destinationCurrency));
            assertThat(result.transfer().conversion()).isEqualTo(conversion);
        }
    }

    private static Account account(AccountId id, String name) {
        return Account.open(id, new AccountName(name), XOF);
    }
}
