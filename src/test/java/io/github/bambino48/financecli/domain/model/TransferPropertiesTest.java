package io.github.bambino48.financecli.domain.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Currency;
import java.util.Random;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class TransferPropertiesTest {

    private static final AccountId SOURCE_ID = new AccountId(new UUID(1, 1));
    private static final AccountId DESTINATION_ID = new AccountId(new UUID(2, 2));
    private static final Currency XOF = Currency.getInstance("XOF");

    @Test
    void generatedTransfersPreserveTotalAssetsAndOriginalStates() {
        Random random = new Random(0x5452414E53464552L);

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
                    .isEqualTo(totalBefore);
            assertThat(source.balance()).isEqualTo(Money.of(Long.toString(sourceUnits), "XOF"));
            assertThat(destination.balance()).isEqualTo(Money.of(Long.toString(destinationUnits), "XOF"));
        }
    }

    private static Account account(AccountId id, String name) {
        return Account.open(id, new AccountName(name), XOF);
    }
}
