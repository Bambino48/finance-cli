package io.github.bambino48.financecli.adapter.in.cli;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.PrintWriter;
import java.io.StringWriter;
import org.junit.jupiter.api.Test;
import picocli.CommandLine;

class FinanceCliTest {
    private final StringWriter output = new StringWriter();
    private final StringWriter errors = new StringWriter();
    private final CommandLine cli =
            FinanceCli.commandLine().setOut(new PrintWriter(output)).setErr(new PrintWriter(errors));

    @Test
    void displaysHelpWithoutArgumentsAndOnRequest() {
        assertThat(cli.execute()).isZero();
        assertThat(cli.execute("--help")).isZero();
        assertThat(output.toString()).contains("Usage: finance-cli", "--version");
        assertThat(errors.toString()).isEmpty();
    }

    @Test
    void displaysTheApplicationVersion() {
        assertThat(cli.execute("--version")).isZero();
        assertThat(output.toString()).contains("FinanceCLI 0.1.0-SNAPSHOT");
    }

    @Test
    void rejectsInvalidInputWithoutEchoingItsValue() {
        assertThat(cli.execute("--password=synthetic-secret")).isEqualTo(2);
        assertThat(errors.toString()).contains("Use --help").doesNotContain("synthetic-secret");
        assertThat(output.toString()).isEmpty();
    }
}
