package io.github.bambino48.financecli.adapter.in.cli;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.bambino48.financecli.application.exception.AccountNotFoundException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import picocli.CommandLine;

class CliAuditTest {
    private final List<String> events = new ArrayList<>();
    private final StringWriter output = new StringWriter();
    private final StringWriter errors = new StringWriter();
    private final CommandLine cli =
            FinanceCli.commandLine().setOut(new PrintWriter(output)).setErr(new PrintWriter(errors));

    @BeforeEach
    void enableAudit() {
        CliAudit.install(cli, Clock.fixed(Instant.parse("2026-01-02T03:04:05Z"), ZoneOffset.UTC), events::add);
    }

    @Test
    void logsACompletedLeafWithoutItsArgumentsOrOutput() {
        assertThat(cli.execute(
                        "currency",
                        "convert",
                        "--from",
                        "EUR",
                        "--to",
                        "XOF",
                        "--amount",
                        "12.50",
                        "--rate",
                        "600",
                        "--rounding",
                        "DOWN"))
                .isZero();
        assertThat(output.toString().strip()).isEqualTo("7500 XOF");
        assertThat(events).containsExactly(event("finance-cli.currency.convert", "success", 0));
    }

    @Test
    void logsFailuresAndRejectedOperationsOnceWithStableOutcomes() {
        cli.addSubcommand("failed", CommandLine.Model.CommandSpec.wrapWithoutInspection((Runnable) () -> {
            throw new IllegalStateException("private fixture");
        }));
        cli.addSubcommand("rejected", CommandLine.Model.CommandSpec.wrapWithoutInspection((Runnable) () -> {
            throw new AccountNotFoundException();
        }));
        assertThat(cli.execute("failed")).isEqualTo(3);
        assertThat(cli.execute("rejected")).isEqualTo(1);
        assertThat(cli.execute("transfer", "--from", "private fixture")).isEqualTo(2);

        assertThat(events)
                .containsExactly(
                        event("finance-cli.failed", "failure", 3),
                        event("finance-cli.rejected", "rejected", 1),
                        event("cli.parse", "invalid_input", 2));
        assertThat(errors.toString()).doesNotContain("private fixture");
    }

    @Test
    void skipsHelpVersionAndCommandGroups() {
        assertThat(cli.execute()).isZero();
        assertThat(cli.execute("--version")).isZero();
        assertThat(cli.execute("account")).isZero();
        assertThat(cli.execute("account", "create", "--help")).isZero();
        assertThat(cli.execute("help", "account")).isZero();
        assertThat(events).isEmpty();
    }

    private static String event(String action, String outcome, int code) {
        return "audit timestamp=2026-01-02T03:04:05Z action=%s outcome=%s exit_code=%d"
                .formatted(action, outcome, code);
    }
}
