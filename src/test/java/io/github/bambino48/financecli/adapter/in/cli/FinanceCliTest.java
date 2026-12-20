package io.github.bambino48.financecli.adapter.in.cli;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.PrintWriter;
import java.io.StringWriter;
import org.junit.jupiter.api.Test;
import picocli.CommandLine;

class FinanceCliTest {
    @Test
    void helpShowsExamplesForNestedCommandsAndRejectsUnknownTopicsSafely() {
        assertThat(cli.execute("help", "transaction", "search")).isZero();
        assertThat(output.toString())
                .contains("Usage: finance-cli transaction search", "Example:", "--sort AMOUNT_DESC");
        output.getBuffer().setLength(0);
        assertThat(cli.execute("help", "transaction", "synthetic-secret")).isEqualTo(2);
        assertThat(errors.toString()).contains("Unknown help topic").doesNotContain("synthetic-secret");
        assertThat(output.toString()).isEmpty();
    }

    @Test
    void noColorDisablesForcedAnsiForNestedHelpAndRestoresTheScheme() {
        var scheme = CommandLine.Help.defaultColorScheme(CommandLine.Help.Ansi.ON);
        cli.setColorScheme(scheme);
        assertThat(cli.execute("account", "create", "--no-color", "--help")).isZero();
        assertThat(output.toString()).contains("Example:", "--name Cash").doesNotContain("\u001b");
        assertThat(cli.getColorScheme()).isSameAs(scheme);
    }

    @Test
    void redactsFailuresFromNestedCommandsAndUsesStderr() {
        registerFixture("fixture", () -> {
            throw new IllegalStateException("synthetic sensitive detail");
        });
        assertThat(cli.execute("fixture")).isEqualTo(3);
        assertThat(errors.toString().strip()).isEqualTo("The command failed unexpectedly.");
        assertThat(output.toString()).isEmpty();
    }

    @Test
    void preservesBusinessRejectionsForNestedCommands() {
        registerFixture("duplicate", () -> {
            throw new io.github.bambino48.financecli.application.exception.AccountAlreadyExistsException();
        });
        registerFixture("missing", () -> {
            throw new io.github.bambino48.financecli.application.exception.CategoryNotFoundException();
        });
        assertThat(cli.execute("duplicate")).isEqualTo(1);
        assertThat(cli.execute("missing")).isEqualTo(1);
        assertThat(errors.toString()).contains("already exists", "Category not found");
        assertThat(output.toString()).isEmpty();
    }

    private void registerFixture(String name, Runnable operation) {
        cli.addSubcommand(name, new CommandLine(CommandLine.Model.CommandSpec.wrapWithoutInspection(operation)));
    }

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
    void initHelpIsAvailableWithoutDatabaseConfiguration() {
        assertThat(cli.execute("help", "init")).isZero();
        assertThat(output.toString()).contains("Usage: finance-cli init", "Flyway");
        assertThat(errors.toString()).isEmpty();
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
