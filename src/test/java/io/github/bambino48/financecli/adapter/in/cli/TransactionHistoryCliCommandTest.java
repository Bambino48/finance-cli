package io.github.bambino48.financecli.adapter.in.cli;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import io.github.bambino48.financecli.adapter.out.persistence.QueryJdbcStub;
import io.github.bambino48.financecli.application.port.in.SearchTransactionsQuery;
import io.github.bambino48.financecli.application.port.in.TransactionEntryKind;
import io.github.bambino48.financecli.application.port.in.TransactionSort;
import io.github.bambino48.financecli.application.port.in.TransactionView;
import io.github.bambino48.financecli.domain.model.AccountId;
import io.github.bambino48.financecli.domain.model.Money;
import io.github.bambino48.financecli.domain.model.TransactionDescription;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import picocli.CommandLine;

class TransactionHistoryCliCommandTest {
    @Test
    void acceptsAllSortsAndRejectsInvalidAmountFilters() {
        for (TransactionSort sort : TransactionSort.values()) {
            assertThat(cli(fixture())
                            .execute(
                                    "--account",
                                    "Cash",
                                    "--sort",
                                    sort.name(),
                                    "--min-amount",
                                    "100",
                                    "--max-amount",
                                    "100"))
                    .isZero();
        }
        assertThat(cli(fixture()).execute("--account", "Cash", "--min-amount", "1e2"))
                .isEqualTo(2);
        assertThat(cli(fixture()).execute("--account", "Cash", "--min-amount", "101", "--max-amount", "100"))
                .isEqualTo(2);
    }

    @Test
    void amountBoundsAreInclusiveAndValidatedByTheQuery() {
        var account = new AccountId(ID);
        var entry = new TransactionView(
                ID,
                account,
                Money.of("10", "XOF"),
                TransactionEntryKind.TRANSFER_IN,
                Optional.empty(),
                LocalDate.parse("2026-01-31"),
                Instant.EPOCH,
                TransactionDescription.empty());
        assertThat(bounds(account, "10", "10").includes(entry)).isTrue();
        assertThat(bounds(account, "11", "20").includes(entry)).isFalse();
        assertThat(bounds(account, "0", "9").includes(entry)).isFalse();
        assertThatIllegalArgumentException().isThrownBy(() -> bounds(account, "-1", "10"));
    }

    private static SearchTransactionsQuery bounds(AccountId account, String min, String max) {
        return new SearchTransactionsQuery(
                account,
                Optional.empty(),
                Optional.empty(),
                Optional.empty(),
                Optional.empty(),
                0,
                10,
                Optional.of(new BigDecimal(min)),
                Optional.of(new BigDecimal(max)),
                TransactionSort.DATE_DESC);
    }

    private static final UUID ID = new UUID(0, 1);
    private final StringWriter output = new StringWriter();
    private final StringWriter errors = new StringWriter();

    @Test
    void rendersHistoryWithCategoryAndCurrency() {
        assertThat(cli(fixture()).execute("--account", "cash", "--kind", "INCOME", "--category", "Salary"))
                .isZero();
        assertThat(output.toString().strip()).isEqualTo(ID + "\t2026-01-31\tINCOME\t100 XOF\t" + ID + "\tSalary");
        assertThat(errors.toString()).isEmpty();
    }

    @Test
    void rejectsAmbiguousCategoryAndFiltersThatCannotMatchTransfers() {
        assertThat(cli(fixture()).execute("--account", "Cash", "--category", "Daily"))
                .isEqualTo(2);
        assertThat(cli(fixture()).execute("--account", "Cash", "--category", "Daily", "--kind", "TRANSFER_IN"))
                .isEqualTo(2);
        assertThat(errors.toString()).contains("Category name is ambiguous", "Transfer entries have no category");
    }

    @Test
    void rejectsInvalidDatesAndRedactsStorageFailures() {
        assertThat(cli(fixture()).execute("--account", "Cash", "--from", "2026-02-01", "--to", "2026-01-31"))
                .isEqualTo(2);
        assertThat(cli(QueryJdbcStub.returning()).execute("--account", "Missing"))
                .isEqualTo(1);
        assertThat(cli(QueryJdbcStub.failing()).execute("--account", "Cash")).isEqualTo(3);
        assertThat(errors.toString())
                .contains("start date", "Account not found", "Storage operation failed")
                .doesNotContain("synthetic query failure");
    }

    private CommandLine cli(DataSource source) {
        return CliErrors.configure(new CommandLine(new TransactionHistoryCliCommand(() -> source)))
                .setOut(new PrintWriter(output))
                .setErr(new PrintWriter(errors));
    }

    private static DataSource fixture() {
        return QueryJdbcStub.returning(Map.ofEntries(
                Map.entry("id", ID),
                Map.entry("display_name", "Cash"),
                Map.entry("version", 0L),
                Map.entry("balance_minor", 100L),
                Map.entry("amount_minor", 100L),
                Map.entry("currency_code", "XOF"),
                Map.entry("currency_fraction_digits", 0),
                Map.entry("account_id", ID),
                Map.entry("category_id", ID),
                Map.entry("entry_kind", "INCOME"),
                Map.entry("occurred_on", LocalDate.parse("2026-01-31")),
                Map.entry("recorded_at", Timestamp.from(Instant.parse("2026-01-31T00:00:00Z"))),
                Map.entry("description", "Salary")));
    }
}
