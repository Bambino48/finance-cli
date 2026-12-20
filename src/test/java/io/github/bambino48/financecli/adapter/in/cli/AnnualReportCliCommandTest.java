package io.github.bambino48.financecli.adapter.in.cli;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.bambino48.financecli.application.port.in.CashFlowQuery;
import io.github.bambino48.financecli.application.port.in.ReadCashFlowUseCase;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import picocli.CommandLine;

class AnnualReportCliCommandTest {
    private final StringWriter output = new StringWriter();
    private final StringWriter errors = new StringWriter();

    @Test
    void requestsTheWholeCalendarYearAndPrintsAnEmptyReport() {
        var command = cli(query -> {
            assertThat(query).isEqualTo(new CashFlowQuery(LocalDate.of(2028, 1, 1), LocalDate.of(2028, 12, 31)));
            return List.of();
        });

        assertThat(command.execute("--year", "2028")).isZero();
        assertThat(output.toString().lines())
                .containsExactly(
                        "Annual financial report: 2028 (2028-01-01 to 2028-12-31)",
                        "No external transactions in this period.");
        assertThat(errors.toString()).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "10000", "invalid"})
    void rejectsInvalidYearsBeforeReadingTransactions(String year) {
        var command = cli(query -> {
            throw new AssertionError("Invalid input must not query storage");
        });

        assertThat(command.execute("--year", year)).isEqualTo(2);
        assertThat(output.toString()).isEmpty();
        assertThat(errors.toString()).isNotBlank();
    }

    private CommandLine cli(ReadCashFlowUseCase cashFlow) {
        return CliErrors.configure(new CommandLine(new AnnualReportCliCommand(cashFlow)))
                .setOut(new PrintWriter(output))
                .setErr(new PrintWriter(errors));
    }
}
