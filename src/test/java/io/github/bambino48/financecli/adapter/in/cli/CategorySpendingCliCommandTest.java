package io.github.bambino48.financecli.adapter.in.cli;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.bambino48.financecli.adapter.out.persistence.PostgreSqlCategorySpending;
import io.github.bambino48.financecli.adapter.out.persistence.QueryJdbcStub;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.math.BigDecimal;
import java.util.Map;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import picocli.CommandLine;

class CategorySpendingCliCommandTest {
    private final StringWriter output = new StringWriter();
    private final StringWriter errors = new StringWriter();

    @Test
    void preservesLargeExactTotalsAndNeutralizesControlCharacters() {
        var source = QueryJdbcStub.returning(Map.of(
                "display_name",
                "Food\t\033\n",
                "currency_code",
                "KWD",
                "currency_fraction_digits",
                3,
                "total_minor",
                new BigDecimal("18446744073709551614")));
        assertThat(cli(source).execute("--from", "2026-01-01", "--to", "2026-01-31"))
                .isZero();
        assertThat(output.toString().lines())
                .containsExactly(
                        "Expenses by category: 2026-01-01 to 2026-01-31",
                        "Currency\tCategory\tExpenses",
                        "KWD\tFood???\t18446744073709551.614");
        assertThat(errors.toString()).isEmpty();
    }

    @Test
    void distinguishesInvalidDateRangesFromStorageFailures() {
        assertThat(cli(QueryJdbcStub.failing()).execute("--from", "2026-02-01", "--to", "2026-01-31"))
                .isEqualTo(2);
        assertThat(cli(QueryJdbcStub.failing()).execute("--from", "2026-01-01", "--to", "2026-01-31"))
                .isEqualTo(3);
        assertThat(output.toString()).isEmpty();
        assertThat(errors.toString()).contains("start date", "Storage operation failed");
    }

    private CommandLine cli(DataSource source) {
        return CliErrors.configure(
                        new CommandLine(new CategorySpendingCliCommand(new PostgreSqlCategorySpending(source))))
                .setOut(new PrintWriter(output))
                .setErr(new PrintWriter(errors));
    }
}
