package io.github.bambino48.financecli.adapter.in.cli;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import io.github.bambino48.financecli.adapter.out.persistence.PostgreSqlFinancialDashboard;
import io.github.bambino48.financecli.adapter.out.persistence.QueryJdbcStub;
import io.github.bambino48.financecli.adapter.out.persistence.exception.StoredCurrencyMetadataException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.math.BigDecimal;
import java.util.Map;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import picocli.CommandLine;

class DashboardCliCommandTest {
    private final StringWriter output = new StringWriter();
    private final StringWriter errors = new StringWriter();

    @Test
    void printsSeparateExactTotalsAndAccountCounts() {
        var source = QueryJdbcStub.returning(row("EUR", 2, "18446744073709551614", 2), row("XOF", 0, "1000", 1));

        assertThat(cli(source).execute()).isZero();
        assertThat(output.toString()).contains("Financial dashboard", "Accounts: 3", "Total balance");
        assertThat(output.toString()
                        .lines()
                        .map(String::strip)
                        .map(line -> line.replaceAll(" +", " "))
                        .toList())
                .containsSubsequence("EUR 2 184467440737095516.14", "XOF 1 1000");
        assertThat(errors.toString()).isEmpty();
    }

    @Test
    void showsAnEmptyDashboardWithoutError() {
        assertThat(cli(QueryJdbcStub.returning()).execute()).isZero();
        assertThat(output.toString()).contains("Accounts: 0", "No accounts yet.");
        assertThat(errors.toString()).isEmpty();
    }

    @Test
    void redactsDatabaseErrorsAndRejectsInvalidStoredCurrencyScale() {
        assertThat(cli(QueryJdbcStub.failing()).execute()).isEqualTo(3);
        assertThat(output.toString()).isEmpty();
        assertThat(errors.toString()).contains("Storage operation failed").doesNotContain("synthetic query failure");
        var invalid = new PostgreSqlFinancialDashboard(QueryJdbcStub.returning(row("EUR", 0, "100", 1)));
        assertThatExceptionOfType(StoredCurrencyMetadataException.class).isThrownBy(invalid::read);
    }

    private CommandLine cli(DataSource source) {
        return CliErrors.configure(new CommandLine(new DashboardCliCommand(new PostgreSqlFinancialDashboard(source))))
                .setOut(new PrintWriter(output))
                .setErr(new PrintWriter(errors));
    }

    private static Map<String, Object> row(String currency, int scale, String minor, long count) {
        return Map.of(
                "currency_code",
                currency,
                "currency_fraction_digits",
                scale,
                "total_minor",
                new BigDecimal(minor),
                "account_count",
                count);
    }
}
