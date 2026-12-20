package io.github.bambino48.financecli.adapter.in.cli;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.function.IntSupplier;
import org.flywaydb.core.api.FlywayException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import picocli.CommandLine;

class InitCliCommandTest {
    private final StringWriter output = new StringWriter();
    private final StringWriter errors = new StringWriter();

    @ParameterizedTest
    @ValueSource(ints = {0, 4})
    void reportsTheNumberOfAppliedMigrations(int applied) {
        assertThat(cli(() -> applied).execute()).isZero();
        assertThat(output.toString().strip())
                .isEqualTo("Database schema is ready. Migrations applied: " + applied + ".");
        assertThat(errors.toString()).isEmpty();
    }

    @Test
    void reportsMigrationFailuresWithoutLeakingDetails() {
        assertThat(cli(() -> {
                            throw new FlywayException("synthetic private detail");
                        })
                        .execute())
                .isEqualTo(3);
        assertThat(errors.toString())
                .contains("Database initialization failed")
                .doesNotContain("synthetic private detail");
        assertThat(output.toString()).isEmpty();
    }

    private CommandLine cli(IntSupplier migrate) {
        return CliErrors.configure(new CommandLine(new InitCliCommand(migrate)))
                .setOut(new PrintWriter(output))
                .setErr(new PrintWriter(errors));
    }
}
