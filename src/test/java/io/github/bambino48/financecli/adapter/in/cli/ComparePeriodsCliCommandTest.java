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

class ComparePeriodsCliCommandTest {
    private final StringWriter output = new StringWriter();
    private final StringWriter errors = new StringWriter();

    @Test
    void reportsSignedExactChangesForACurrencyPresentOnlyInTheBaseline() {
        var source = QueryJdbcStub.returning(Map.of(
                "currency_code",
                "KWD",
                "currency_fraction_digits",
                3,
                "baseline_income_minor",
                new BigDecimal("18446744073709551614"),
                "baseline_expense_minor",
                new BigDecimal("115"),
                "comparison_income_minor",
                BigDecimal.ZERO,
                "comparison_expense_minor",
                BigDecimal.ZERO));
        assertThat(run(source, "2026-01-01", "2026-02-01")).isZero();
        assertThat(output.toString().lines())
                .containsExactly(
                        "Baseline: 2026-01-01 to 2026-01-31",
                        "Comparison: 2026-02-01 to 2026-02-28",
                        "Currency\tMetric\tBaseline\tComparison\tChange",
                        "KWD\tIncome\t18446744073709551.614\t0.000\t-18446744073709551.614",
                        "KWD\tExpenses\t0.115\t0.000\t-0.115",
                        "KWD\tNet\t18446744073709551.499\t0.000\t-18446744073709551.499");
        assertThat(errors.toString()).isEmpty();
    }

    @Test
    void reportsNoActivityWhenBothPeriodsAreEmpty() {
        assertThat(run(QueryJdbcStub.returning(), "2026-01-01", "2026-01-01")).isZero();
        assertThat(output.toString()).contains("No external transactions in either period.");
    }

    @Test
    void validatesBothDateRangesBeforeReadingAndRedactsStorageErrors() {
        var source = QueryJdbcStub.failing();
        assertThat(run(source, "2026-02-01", "2026-02-01")).isEqualTo(2);
        assertThat(run(source, "2026-01-01", "2026-03-01")).isEqualTo(2);
        assertThat(run(source, "2026-01-01", "2026-02-01")).isEqualTo(3);
        assertThat(output.toString()).isEmpty();
        assertThat(errors.toString())
                .contains("start date", "Storage operation failed")
                .doesNotContain("synthetic query failure");
    }

    private int run(DataSource source, String baselineFrom, String from) {
        return CliErrors.configure(new CommandLine(new ComparePeriodsCliCommand(new PostgreSqlCashFlow(source))))
                .setOut(new PrintWriter(output))
                .setErr(new PrintWriter(errors))
                .execute(
                        "--baseline-from",
                        baselineFrom,
                        "--baseline-to",
                        "2026-01-31",
                        "--from",
                        from,
                        "--to",
                        "2026-02-28");
    }
}
