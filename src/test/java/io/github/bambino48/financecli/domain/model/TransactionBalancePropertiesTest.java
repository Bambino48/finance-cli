package io.github.bambino48.financecli.domain.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Currency;
import java.util.Random;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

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

    @ParameterizedTest
    @CsvSource({"XOF, 100, 20, 30, 50", "KWD, 1.125, 0.020, 0.300, 0.805"})
    void preservesAssetEffectsForTheLedgerMigration(
            String currency, String incomeValue, String expenseValue, String transferValue, String sourceValue) {
        var source = Account.open(ACCOUNT_ID, new AccountName("Cash"), Currency.getInstance(currency));
        var destination =
                Account.open(new AccountId(new UUID(1, 2)), new AccountName("Reserve"), Currency.getInstance(currency));
        var income = Money.of(incomeValue, currency);
        var expense = Money.of(expenseValue, currency);
        var moved = Money.of(transferValue, currency);
        var note = TransactionDescription.empty();

        var funded = source.apply(
                Transaction.income(transactionId(0, 0), ACCOUNT_ID, income, INCOME_CATEGORY, DATE, RECORDED_AT, note));
        assertThat(funded.balance()).isEqualTo(income);
        var afterExpense = funded.apply(Transaction.expense(
                transactionId(0, 1), ACCOUNT_ID, expense, EXPENSE_CATEGORY, DATE, RECORDED_AT, note));
        assertThat(afterExpense.balance()).isEqualTo(income.subtract(expense));

        var result = Transfer.execute(
                new TransferId(new UUID(1, 3)), afterExpense, destination, moved, DATE, RECORDED_AT, note);
        assertThat(result.source().balance()).isEqualTo(Money.of(sourceValue, currency));
        assertThat(result.destination().balance()).isEqualTo(moved);
        assertThat(result.source().balance().add(result.destination().balance()))
                .isEqualTo(income.subtract(expense));
    }

    private static TransactionId transactionId(int sample, int kind) {
        return new TransactionId(new UUID(sample, kind));
    }
}
