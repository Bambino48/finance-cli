package io.github.bambino48.financecli.adapter.in.cli;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.bambino48.financecli.application.port.in.CashFlowQuery;
import io.github.bambino48.financecli.application.port.in.ReadCashFlowUseCase;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import picocli.CommandLine;

class MonthlyReportCliCommandTest {
    private final StringWriter output = new StringWriter();
    private final StringWriter errors = new StringWriter();

    @Test
    void includesLeapDayAndPrintsAnEmptyReportWithoutError() {
        var command = cli(query -> {
            assertThat(query).isEqualTo(new CashFlowQuery(LocalDate.of(2028, 2, 1), LocalDate.of(2028, 2, 29)));
            return List.of();
        });

        assertThat(command.execute("--month", "2028-02")).isZero();
        assertThat(output.toString().lines())
                .containsExactly(
                        "Monthly financial report: 2028-02 (2028-02-01 to 2028-02-29)",
                        "No external transactions in this period.");
        assertThat(errors.toString()).isEmpty();
    }

    @Test
    void rejectsAnInvalidMonthBeforeReadingTransactions() {
        var command = cli(query -> {
            throw new AssertionError("Invalid input must not query storage");
        });

        assertThat(command.execute("--month", "2028-13")).isEqualTo(2);
        assertThat(output.toString()).isEmpty();
        assertThat(errors.toString()).contains("Invalid arguments. Use --help for usage.");
    }

    private CommandLine cli(ReadCashFlowUseCase cashFlow) {
        return CliErrors.configure(new CommandLine(new MonthlyReportCliCommand(cashFlow)))
                .setOut(new PrintWriter(output))
                .setErr(new PrintWriter(errors));
    }
}
