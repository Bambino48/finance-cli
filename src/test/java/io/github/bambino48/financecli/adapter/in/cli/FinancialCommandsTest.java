package io.github.bambino48.financecli.adapter.in.cli;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.bambino48.financecli.adapter.out.persistence.QueryJdbcStub;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.math.BigDecimal;
import java.time.Clock;
import java.util.Map;
import java.util.function.Supplier;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import picocli.CommandLine;

class FinancialCommandsTest {
    private final StringWriter output = new StringWriter();
    private final StringWriter errors = new StringWriter();

    @Test
    void registersCommandsAndDisplaysHelpWithoutResolvingStorage() {
        var command = cli(() -> {
            throw new AssertionError("Help must not resolve PostgreSQL");
        });
        assertThat(command.execute("import", "--help")).isZero();
        assertThat(output.toString()).contains("Usage: finance-cli import");
        assertThat(errors.toString()).isEmpty();
    }

    @Test
    void wiresForecastThroughTheCashFlowAdapter() {
        var source = QueryJdbcStub.returning(Map.of(
                "currency_code",
                "XOF",
                "currency_fraction_digits",
                0,
                "income_minor",
                new BigDecimal("100"),
                "expense_minor",
                new BigDecimal("20")));
        assertThat(forecast(cli(() -> source))).isZero();
        assertThat(output.toString()).contains("XOF\t200\t40\t160");
        assertThat(errors.toString()).isEmpty();
    }

    @Test
    void reportsAnEmptyForecastThroughTheConfiguredAdapter() {
        assertThat(forecast(cli(QueryJdbcStub::returning))).isZero();
        assertThat(output.toString()).contains("No external transactions in the baseline period.");
        assertThat(errors.toString()).isEmpty();
    }

    private static int forecast(CommandLine cli) {
        return cli.execute(
                "report",
                "forecast",
                "--baseline-from",
                "2026-01-01",
                "--baseline-to",
                "2026-01-01",
                "--from",
                "2026-01-02",
                "--to",
                "2026-01-03");
    }

    private CommandLine cli(Supplier<DataSource> source) {
        var root = new CommandLine(new FinanceCli());
        FinancialCommands.register(root, source, Clock.systemUTC());
        return CliErrors.configure(root).setOut(new PrintWriter(output)).setErr(new PrintWriter(errors));
    }
}
