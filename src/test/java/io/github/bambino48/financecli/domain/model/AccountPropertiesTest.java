package io.github.bambino48.financecli.domain.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Currency;
import java.util.Random;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class AccountPropertiesTest {

    private static final AccountId ID = new AccountId(UUID.fromString("2cb2c7f2-0700-4d98-ae66-6a36ad070dd9"));
    private static final Currency XOF = Currency.getInstance("XOF");
    private static final long SEED = 0x4143434F554E544CL;

    @Test
    void creditThenDebitOfAnyPositiveGeneratedAmountRestoresTheAccount() {
        Random random = new Random(SEED);
        Account initial = Account.open(ID, new AccountName("Cash"), XOF);

        for (int index = 0; index < 10_000; index++) {
            long units = random.nextLong(1, 1_000_000_000L);
            Money amount = Money.of(Long.toString(units), "XOF");

            assertThat(initial.credit(amount).debit(amount)).isEqualTo(initial);
        }
    }
}
