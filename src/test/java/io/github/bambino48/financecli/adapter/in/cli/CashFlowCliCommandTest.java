package io.github.bambino48.financecli.adapter.in.cli;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.bambino48.financecli.adapter.out.persistence.PostgreSqlCashFlow;
import io.github.bambino48.financecli.adapter.out.persistence.QueryJdbcStub;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.math.BigDecimal;
import java.util.Map;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import picocli.CommandLine;

class CashFlowCliCommandTest {
    private final StringWriter output = new StringWriter();
    private final StringWriter errors = new StringWriter();

    @Test
    void printsExactSurplusesAndDeficitsSeparatelyByCurrency() {
        var source = QueryJdbcStub.returning(row("EUR", 2, "18446744073709551614", "115"), row("XOF", 0, "0", "500"));
        assertThat(cli(source).execute("--from", "2026-01-01", "--to", "2026-01-31"))
                .isZero();
        assertThat(output.toString().lines())
                .containsExactly(
                        "Cash flow: 2026-01-01 to 2026-01-31",
                        "Currency\tIncome\tExpenses\tNet",
                        "EUR\t184467440737095516.14\t1.15\t184467440737095514.99",
                        "XOF\t0\t500\t-500");
        assertThat(errors.toString()).isEmpty();
    }

    @Test
    void acceptsASingleDayAndReportsAnEmptyPeriod() {
        assertThat(cli(QueryJdbcStub.returning()).execute("--from", "2026-01-31", "--to", "2026-01-31"))
                .isZero();
        assertThat(output.toString()).contains("No external transactions");
    }

    @Test
    void distinguishesInvalidRangesAndStorageFailures() {
        var command = cli(QueryJdbcStub.failing());
        assertThat(command.execute("--from", "2026-02-01", "--to", "2026-01-31"))
                .isEqualTo(2);
        assertThat(command.execute("--from", "2026-01-01", "--to", "2026-01-31"))
                .isEqualTo(3);
        assertThat(output.toString()).isEmpty();
        assertThat(errors.toString())
                .contains("start date", "Storage operation failed")
                .doesNotContain("synthetic query failure");
    }

    private CommandLine cli(DataSource source) {
        return CliErrors.configure(new CommandLine(new CashFlowCliCommand(new PostgreSqlCashFlow(source))))
                .setOut(new PrintWriter(output))
                .setErr(new PrintWriter(errors));
    }

    private static Map<String, Object> row(String currency, int scale, String income, String expenses) {
        return Map.of(
                "currency_code",
                currency,
                "currency_fraction_digits",
                scale,
                "income_minor",
                new BigDecimal(income),
                "expense_minor",
                new BigDecimal(expenses));
    }
}
