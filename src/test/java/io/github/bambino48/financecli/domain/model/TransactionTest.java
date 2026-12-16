package io.github.bambino48.financecli.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import io.github.bambino48.financecli.domain.model.exception.CategoryTypeMismatchException;
import io.github.bambino48.financecli.domain.model.exception.InvalidTransactionAmountException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class TransactionTest {

    private static final TransactionId ID = new TransactionId(UUID.fromString("6fb76875-b128-4a6b-98e1-8b2425f491f4"));
    private static final AccountId ACCOUNT_ID = new AccountId(UUID.fromString("2cb2c7f2-0700-4d98-ae66-6a36ad070dd9"));
    private static final CategoryId CATEGORY_ID =
            new CategoryId(UUID.fromString("9eebdf59-df42-452c-84bf-d351307f8431"));
    private static final LocalDate DATE = LocalDate.of(2026, 1, 15);
    private static final Instant RECORDED_AT = Instant.parse("2026-01-15T10:15:30Z");
    private static final TransactionDescription DESCRIPTION = new TransactionDescription("Synthetic payroll");

    @Test
    void createsIncomeWithAllImmutableValues() {
        Category category = category(CategoryType.INCOME);

        Transaction transaction =
                Transaction.income(ID, ACCOUNT_ID, Money.of("250000", "XOF"), category, DATE, RECORDED_AT, DESCRIPTION);

        assertThat(transaction.id()).isEqualTo(ID);
        assertThat(transaction.accountId()).isEqualTo(ACCOUNT_ID);
        assertThat(transaction.amount()).isEqualTo(Money.of("250000", "XOF"));
        assertThat(transaction.kind()).isEqualTo(TransactionKind.INCOME);
        assertThat(transaction.categoryId()).isEqualTo(CATEGORY_ID);
        assertThat(transaction.occurredOn()).isEqualTo(DATE);
        assertThat(transaction.recordedAt()).isEqualTo(RECORDED_AT);
        assertThat(transaction.description()).isEqualTo(DESCRIPTION);
        assertThat(transaction).hasToString("Transaction[id=%s, kind=INCOME]", ID);
    }

    @Test
    void createsExpenseWithExpenseCategory() {
        Transaction transaction = Transaction.expense(
                ID,
                ACCOUNT_ID,
                Money.of("2500", "XOF"),
                category(CategoryType.EXPENSE),
                DATE,
                RECORDED_AT,
                TransactionDescription.empty());

        assertThat(transaction.kind()).isEqualTo(TransactionKind.EXPENSE);
        assertThat(transaction.categoryId()).isEqualTo(CATEGORY_ID);
    }

    @Test
    void rejectsCategoryThatDoesNotMatchTransactionKind() {
        assertThatExceptionOfType(CategoryTypeMismatchException.class)
                .isThrownBy(() -> Transaction.income(
                        ID,
                        ACCOUNT_ID,
                        Money.of("1", "XOF"),
                        category(CategoryType.EXPENSE),
                        DATE,
                        RECORDED_AT,
                        DESCRIPTION))
                .withMessage("INCOME transaction requires INCOME category but was EXPENSE");
        assertThatExceptionOfType(CategoryTypeMismatchException.class)
                .isThrownBy(() -> Transaction.expense(
                        ID,
                        ACCOUNT_ID,
                        Money.of("1", "XOF"),
                        category(CategoryType.INCOME),
                        DATE,
                        RECORDED_AT,
                        DESCRIPTION));
    }

    @Test
    void rejectsZeroAndNegativeAmounts() {
        Category income = category(CategoryType.INCOME);

        assertThatExceptionOfType(InvalidTransactionAmountException.class)
                .isThrownBy(() -> Transaction.income(
                        ID,
                        ACCOUNT_ID,
                        Money.zero(Money.of("1", "XOF").currency()),
                        income,
                        DATE,
                        RECORDED_AT,
                        DESCRIPTION));
        assertThatExceptionOfType(InvalidTransactionAmountException.class)
                .isThrownBy(() -> Transaction.income(
                        ID, ACCOUNT_ID, Money.of("-1", "XOF"), income, DATE, RECORDED_AT, DESCRIPTION));
    }

    @Test
    void rejectsNullRequiredValues() {
        Category income = category(CategoryType.INCOME);
        Money amount = Money.of("1", "XOF");

        assertThatNullPointerException()
                .isThrownBy(() -> Transaction.income(null, ACCOUNT_ID, amount, income, DATE, RECORDED_AT, DESCRIPTION));
        assertThatNullPointerException()
                .isThrownBy(() -> Transaction.income(ID, null, amount, income, DATE, RECORDED_AT, DESCRIPTION));
        assertThatNullPointerException()
                .isThrownBy(() -> Transaction.income(ID, ACCOUNT_ID, null, income, DATE, RECORDED_AT, DESCRIPTION));
        assertThatNullPointerException()
                .isThrownBy(() -> Transaction.income(ID, ACCOUNT_ID, amount, null, DATE, RECORDED_AT, DESCRIPTION));
        assertThatNullPointerException()
                .isThrownBy(() -> Transaction.income(ID, ACCOUNT_ID, amount, income, null, RECORDED_AT, DESCRIPTION));
        assertThatNullPointerException()
                .isThrownBy(() -> Transaction.income(ID, ACCOUNT_ID, amount, income, DATE, null, DESCRIPTION));
        assertThatNullPointerException()
                .isThrownBy(() -> Transaction.income(ID, ACCOUNT_ID, amount, income, DATE, RECORDED_AT, null));
    }

    private static Category category(CategoryType type) {
        return new Category(CATEGORY_ID, new CategoryName("Synthetic category"), type);
    }
}
