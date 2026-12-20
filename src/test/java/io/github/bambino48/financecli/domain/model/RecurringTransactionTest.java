package io.github.bambino48.financecli.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import io.github.bambino48.financecli.domain.model.exception.CategoryTypeMismatchException;
import io.github.bambino48.financecli.domain.model.exception.InvalidTransactionAmountException;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class RecurringTransactionTest {
    private static final UUID ID = new UUID(0, 1);
    private static final AccountId ACCOUNT = new AccountId(new UUID(0, 2));
    private static final Category EXPENSE =
            new Category(new CategoryId(new UUID(0, 3)), new CategoryName("Rent"), CategoryType.EXPENSE);
    private static final Money AMOUNT = Money.of("750.25", "EUR");
    private static final TransactionDescription NOTE = new TransactionDescription("Apartment lease");

    @Test
    void keepsTheMonthlyAnchorAfterLeapAndShortMonths() {
        var rule = rule("2024-01-31", RecurrenceFrequency.MONTHLY);
        assertThat(rule.occurrenceOn(0)).isEqualTo(LocalDate.parse("2024-01-31"));
        assertThat(rule.occurrenceOn(1)).isEqualTo(LocalDate.parse("2024-02-29"));
        assertThat(rule.occurrenceOn(2)).isEqualTo(LocalDate.parse("2024-03-31"));
        assertThat(rule.occurrenceOn(3)).isEqualTo(LocalDate.parse("2024-04-30"));
        assertThat(rule.occurrenceOn(12)).isEqualTo(LocalDate.parse("2025-01-31"));
    }

    @Test
    void supportsWeeklyAndYearlyRulesWithoutDateDrift() {
        var weekly = rule("2026-12-28", RecurrenceFrequency.WEEKLY);
        assertThat(weekly.occurrenceOn(1)).isEqualTo(LocalDate.parse("2027-01-04"));
        var yearly = rule("2024-02-29", RecurrenceFrequency.YEARLY);
        assertThat(yearly.occurrenceOn(1)).isEqualTo(LocalDate.parse("2025-02-28"));
        assertThat(yearly.occurrenceOn(4)).isEqualTo(LocalDate.parse("2028-02-29"));
    }

    @Test
    void keepsIncomeRuleDataAndRedactsDiagnostics() {
        var salary = new Category(new CategoryId(new UUID(0, 4)), new CategoryName("Salary"), CategoryType.INCOME);
        var rule = new RecurringTransaction(
                ID,
                ACCOUNT,
                salary,
                TransactionKind.INCOME,
                AMOUNT,
                LocalDate.of(2026, 1, 1),
                RecurrenceFrequency.MONTHLY,
                NOTE);
        assertThat(rule.category()).isEqualTo(salary);
        assertThat(rule.kind()).isEqualTo(TransactionKind.INCOME);
        assertThat(rule.amount()).isEqualTo(AMOUNT);
        assertThat(rule.accountId()).isEqualTo(ACCOUNT);
        assertThat(rule.toString()).isEqualTo("RecurringTransaction[id=" + ID + "]");
    }

    @Test
    void rejectsInvalidRuleInputsAndOccurrenceIndices() {
        LocalDate date = LocalDate.of(2026, 1, 1);
        assertThatIllegalArgumentException()
                .isThrownBy(
                        () -> rule("2026-01-01", RecurrenceFrequency.MONTHLY).occurrenceOn(-1));
        assertThatExceptionOfType(CategoryTypeMismatchException.class)
                .isThrownBy(() -> new RecurringTransaction(
                        ID, ACCOUNT, EXPENSE, TransactionKind.INCOME, AMOUNT, date, RecurrenceFrequency.MONTHLY, NOTE));
        assertThatExceptionOfType(InvalidTransactionAmountException.class)
                .isThrownBy(() -> new RecurringTransaction(
                        ID,
                        ACCOUNT,
                        EXPENSE,
                        TransactionKind.EXPENSE,
                        Money.of("0", "EUR"),
                        date,
                        RecurrenceFrequency.MONTHLY,
                        NOTE));
        assertThatNullPointerException().isThrownBy(() -> rule("2026-01-01", null));
    }

    private static RecurringTransaction rule(String date, RecurrenceFrequency frequency) {
        return new RecurringTransaction(
                ID, ACCOUNT, EXPENSE, TransactionKind.EXPENSE, AMOUNT, LocalDate.parse(date), frequency, NOTE);
    }
}
