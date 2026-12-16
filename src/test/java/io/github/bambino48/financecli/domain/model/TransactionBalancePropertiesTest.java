package io.github.bambino48.financecli.domain.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Currency;
import java.util.Random;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class TransactionBalancePropertiesTest {

    private static final AccountId ACCOUNT_ID = new AccountId(UUID.fromString("2cb2c7f2-0700-4d98-ae66-6a36ad070dd9"));
    private static final Category INCOME_CATEGORY = new Category(
            new CategoryId(UUID.fromString("9eebdf59-df42-452c-84bf-d351307f8431")),
            new CategoryName("Synthetic income"),
            CategoryType.INCOME);
    private static final Category EXPENSE_CATEGORY = new Category(
            new CategoryId(UUID.fromString("d53ca173-7ff9-4db8-b423-c9cd066aa305")),
            new CategoryName("Synthetic expense"),
            CategoryType.EXPENSE);
    private static final LocalDate DATE = LocalDate.of(2026, 1, 15);
    private static final Instant RECORDED_AT = Instant.parse("2026-01-15T10:15:30Z");

    @Test
    void applyingEqualGeneratedIncomeAndExpenseRestoresTheInitialBalance() {
        Random random = new Random(0x5452414E5341434CL);
        Account initial = Account.open(ACCOUNT_ID, new AccountName("Cash"), Currency.getInstance("XOF"));

        for (int index = 0; index < 10_000; index++) {
            String units = Long.toString(random.nextLong(1, 1_000_000_000L));
            Money amount = Money.of(units, "XOF");
            Transaction income = Transaction.income(
                    transactionId(index, 0),
                    ACCOUNT_ID,
                    amount,
                    INCOME_CATEGORY,
                    DATE,
                    RECORDED_AT,
                    TransactionDescription.empty());
            Transaction expense = Transaction.expense(
                    transactionId(index, 1),
                    ACCOUNT_ID,
                    amount,
                    EXPENSE_CATEGORY,
                    DATE,
                    RECORDED_AT,
                    TransactionDescription.empty());

            assertThat(initial.apply(income).apply(expense)).isEqualTo(initial);
        }
    }

    private static TransactionId transactionId(int sample, int kind) {
        return new TransactionId(new UUID(sample, kind));
    }
}
