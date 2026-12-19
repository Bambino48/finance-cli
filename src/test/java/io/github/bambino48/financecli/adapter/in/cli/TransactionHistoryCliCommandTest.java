package io.github.bambino48.financecli.adapter.in.cli;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.bambino48.financecli.adapter.out.persistence.QueryJdbcStub;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import picocli.CommandLine;

class TransactionHistoryCliCommandTest {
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
        assertThat(cli(QueryJdbcStub.failing()).execute("--account", "Cash")).isEqualTo(1);
        assertThat(errors.toString())
                .contains("Invalid history arguments", "Account not found", "local PostgreSQL")
                .doesNotContain("synthetic query failure");
    }

    private CommandLine cli(DataSource source) {
        return new CommandLine(new TransactionHistoryCliCommand(() -> source))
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
