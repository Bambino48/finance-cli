package io.github.bambino48.financecli.adapter.in.cli;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.PrintWriter;
import java.io.StringWriter;
import org.junit.jupiter.api.Test;
import picocli.CommandLine;

class FinanceCliTest {
    @Test
    void discoversFinancialCommandsAndShowsNestedHelp() {
        assertThat(cli.execute("--help")).isZero();
        assertThat(output.toString())
                .contains("init", "account", "category", "income", "expense", "transfer", "transaction");
        output.getBuffer().setLength(0);
        assertThat(cli.execute("account")).isZero();
        assertThat(output.toString()).contains("create", "list", "balance");
        assertThat(cli.execute("transaction", "search", "--help")).isZero();
        assertThat(output.toString()).contains("finance-cli transaction search");
        assertThat(errors.toString()).isEmpty();
    }

    @Test
    void pendingOperationFailsExplicitly() {
        assertThat(cli.execute("income", "add")).isEqualTo(1);
        assertThat(errors.toString()).contains("not available yet");
        assertThat(output.toString()).isEmpty();
    }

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
