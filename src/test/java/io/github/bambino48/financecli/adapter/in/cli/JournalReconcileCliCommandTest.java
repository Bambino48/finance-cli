package io.github.bambino48.financecli.adapter.in.cli;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.bambino48.financecli.adapter.out.persistence.PostgreSqlAccountReconciliation;
import io.github.bambino48.financecli.adapter.out.persistence.QueryJdbcStub;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import picocli.CommandLine;

class JournalReconcileCliCommandTest {
    private final StringWriter output = new StringWriter();
    private final StringWriter errors = new StringWriter();

    @Test
    void reportsExactDifferencesByAccountAndCurrency() {
        var command =
                cli(QueryJdbcStub.returning(row("XOF", 0, 250, "250"), row("KWD", 3, 1125, "18446744073709551614")));
        assertThat(command.execute()).isEqualTo(1);
        assertThat(output.toString())
                .contains(
                        "\tXOF\t250\t250\t0",
                        "\tKWD\t1.125\t18446744073709551.614\t-18446744073709550.489",
                        "Accounts checked: 2. Discrepancies: 1.");
        assertThat(errors.toString()).isEmpty();
    }

    @Test
    void handlesAnEmptyDatabaseAnUnknownAccountAndStorageFailure() {
        assertThat(cli(QueryJdbcStub.returning()).execute()).isZero();
        assertThat(cli(QueryJdbcStub.returning()).execute("--account", "Unknown"))
                .isEqualTo(1);
        assertThat(cli(QueryJdbcStub.failing()).execute()).isEqualTo(3);
        assertThat(output.toString()).contains("Accounts checked: 0. Discrepancies: 0.");
        assertThat(errors.toString())
                .contains("Account not found", "Storage operation failed")
                .doesNotContain("synthetic query failure");
    }

    private CommandLine cli(DataSource source) {
        return CliErrors.configure(
                        new CommandLine(new JournalReconcileCliCommand(new PostgreSqlAccountReconciliation(source))))
                .setOut(new PrintWriter(output))
                .setErr(new PrintWriter(errors));
    }

    private static Map<String, Object> row(String code, int scale, long balance, String journal) {
        return Map.of(
                "id",
                UUID.randomUUID(),
                "currency_code",
                code,
                "currency_fraction_digits",
                scale,
                "balance_minor",
                balance,
                "journal_minor",
                new BigDecimal(journal));
    }
}
