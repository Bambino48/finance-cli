package io.github.bambino48.financecli.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import io.github.bambino48.financecli.domain.model.exception.AccountMismatchException;
import io.github.bambino48.financecli.domain.model.exception.CurrencyMismatchException;
import io.github.bambino48.financecli.domain.model.exception.InsufficientFundsException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Currency;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class AccountTransactionTest {

    private static final AccountId ACCOUNT_ID = new AccountId(UUID.fromString("2cb2c7f2-0700-4d98-ae66-6a36ad070dd9"));
    private static final AccountId OTHER_ACCOUNT_ID =
            new AccountId(UUID.fromString("f3fbd300-f314-4721-85dc-23fa959c3e8a"));

    @Test
    void appliesIncomeAndExpenseToTheTargetAccount() {
        Account initial = account();
        Account funded = initial.apply(transaction(TransactionKind.INCOME, ACCOUNT_ID, "10000", "XOF"));
        Account spent = funded.apply(transaction(TransactionKind.EXPENSE, ACCOUNT_ID, "2500", "XOF"));

        assertThat(initial.balance()).isEqualTo(Money.zero(Currency.getInstance("XOF")));
        assertThat(funded.balance()).isEqualTo(Money.of("10000", "XOF"));
        assertThat(spent.balance()).isEqualTo(Money.of("7500", "XOF"));
    }

    @Test
    void rejectsTransactionForAnotherAccount() {
        Account account = account();

        assertThatExceptionOfType(AccountMismatchException.class)
                .isThrownBy(() -> account.apply(transaction(TransactionKind.INCOME, OTHER_ACCOUNT_ID, "1", "XOF")))
                .withMessage("Account mismatch: expected %s but was %s", ACCOUNT_ID, OTHER_ACCOUNT_ID);
    }

    @Test
    void rejectsTransactionInAnotherCurrency() {
        Account account = account();

        assertThatExceptionOfType(CurrencyMismatchException.class)
                .isThrownBy(() -> account.apply(transaction(TransactionKind.INCOME, ACCOUNT_ID, "1.00", "EUR")));
    }

    @Test
    void rejectedExpenseLeavesOriginalAccountUnchanged() {
        Account account = account().credit(Money.of("1000", "XOF"));

        assertThatExceptionOfType(InsufficientFundsException.class)
                .isThrownBy(() -> account.apply(transaction(TransactionKind.EXPENSE, ACCOUNT_ID, "1001", "XOF")));
        assertThat(account.balance()).isEqualTo(Money.of("1000", "XOF"));
    }

    @Test
    void rejectsNullTransaction() {
        assertThatNullPointerException().isThrownBy(() -> account().apply(null));
    }

    private static Account account() {
        return Account.open(ACCOUNT_ID, new AccountName("Cash"), Currency.getInstance("XOF"));
    }

    private static Transaction transaction(TransactionKind kind, AccountId accountId, String amount, String currency) {
        CategoryType categoryType = kind.requiredCategoryType();
        Category category = new Category(
                new CategoryId(UUID.fromString("9eebdf59-df42-452c-84bf-d351307f8431")),
                new CategoryName("Synthetic"),
                categoryType);
        TransactionId id = new TransactionId(UUID.fromString("6fb76875-b128-4a6b-98e1-8b2425f491f4"));
        LocalDate date = LocalDate.of(2026, 1, 15);
        Instant recordedAt = Instant.parse("2026-01-15T10:15:30Z");
        return kind == TransactionKind.INCOME
                ? Transaction.income(
                        id,
                        accountId,
                        Money.of(amount, currency),
                        category,
                        date,
                        recordedAt,
                        TransactionDescription.empty())
                : Transaction.expense(
                        id,
                        accountId,
                        Money.of(amount, currency),
                        category,
                        date,
                        recordedAt,
                        TransactionDescription.empty());
    }
}
