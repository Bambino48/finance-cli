package io.github.bambino48.financecli.domain.model;

import static io.github.bambino48.financecli.domain.model.PostingAmount.Side.CREDIT;
import static io.github.bambino48.financecli.domain.model.PostingAmount.Side.DEBIT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.bambino48.financecli.domain.model.exception.CurrencyMismatchException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Currency;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class JournalEntryTest {
    private static final Currency KWD = Currency.getInstance("KWD");
    private static final LedgerAccount CASH = new LedgerAccount.Asset(new AccountId(new UUID(0, 1)), KWD);
    private static final LedgerAccount RESERVE = new LedgerAccount.Asset(new AccountId(new UUID(0, 2)), KWD);
    private static final UUID ID = new UUID(0, 3);
    private static final LocalDate DATE = LocalDate.of(2028, 2, 29);
    private static final Instant RECORDED = Instant.parse("2028-03-01T01:00:00Z");
    private static final TransactionDescription NOTE = new TransactionDescription("Synthetic operation");

    @Test
    void preservesAccountAssignmentsOrderAndOperationMetadata() {
        var debit = line(RESERVE, DEBIT, "1.125");
        var credit = line(CASH, CREDIT, "1.125");
        var lines = new ArrayList<>(List.of(debit, credit));
        var entry = journal(lines);
        lines.clear();

        assertThat(entry.id()).isEqualTo(ID);
        assertThat(entry.occurredOn()).isEqualTo(DATE);
        assertThat(entry.recordedAt()).isEqualTo(RECORDED);
        assertThat(entry.description()).isEqualTo(NOTE);
        assertThat(entry.entries()).containsExactly(debit, credit);
        assertThatThrownBy(() -> entry.entries().clear()).isInstanceOf(UnsupportedOperationException.class);
        assertThat(entry.toString()).isEqualTo("JournalEntry[id=" + ID + "]");
    }

    @Test
    void representsRevenueExpensesAndOpeningEquity() {
        var category = new CategoryId(new UUID(0, 4));
        var income = new LedgerAccount.Nominal(category, CategoryType.INCOME, KWD);
        var expense = new LedgerAccount.Nominal(new CategoryId(new UUID(0, 5)), CategoryType.EXPENSE, KWD);
        var equity = new LedgerAccount.OpeningEquity(KWD);
        assertThat(income)
                .isNotEqualTo(new LedgerAccount.Nominal(category, CategoryType.INCOME, Currency.getInstance("XOF")));
        assertThat(journal(List.of(line(CASH, DEBIT, "1.000"), line(income, CREDIT, "1.000")))
                        .entries())
                .hasSize(2);
        assertThat(journal(List.of(line(expense, DEBIT, "0.125"), line(CASH, CREDIT, "0.125")))
                        .entries())
                .hasSize(2);
        assertThat(journal(List.of(line(CASH, DEBIT, "2.000"), line(equity, CREDIT, "2.000")))
                        .entries())
                .hasSize(2);
    }

    @Test
    void rejectsWrongCurrenciesAndUnbalancedEntries() {
        assertThatThrownBy(() -> new LedgerEntry(CASH, new PostingAmount(DEBIT, Money.of("1", "XOF"))))
                .isInstanceOf(CurrencyMismatchException.class);
        assertThatIllegalArgumentException().isThrownBy(() -> journal(List.of(line(CASH, DEBIT, "1.000"))));
        assertThatIllegalArgumentException()
                .isThrownBy(() -> journal(List.of(line(CASH, DEBIT, "1.000"), line(RESERVE, CREDIT, "0.999"))));
    }

    private static JournalEntry journal(List<LedgerEntry> lines) {
        return new JournalEntry(ID, DATE, RECORDED, NOTE, lines);
    }

    private static LedgerEntry line(LedgerAccount account, PostingAmount.Side side, String amount) {
        return new LedgerEntry(account, new PostingAmount(side, Money.of(amount, "KWD")));
    }
}
