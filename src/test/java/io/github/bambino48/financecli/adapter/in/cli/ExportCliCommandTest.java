package io.github.bambino48.financecli.adapter.in.cli;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import picocli.CommandLine;

class ExportCliCommandTest {
    @TempDir
    Path directory;

    private final StringWriter errors = new StringWriter();

    @Test
    void rejectsInvalidFormatsPathsAndDatesBeforeReading() {
        var cli = cli((account, from, to) -> {
            throw new AssertionError("Invalid arguments must not read transactions");
        });
        assertThat(run(cli, "xml", directory.resolve("history.csv"))).isEqualTo(2);
        assertThat(run(cli, "json", directory.resolve("history.csv"))).isEqualTo(2);
        assertThat(run(cli, "csv", directory.getRoot())).isEqualTo(2);
        assertThat(run(cli, "csv", directory.resolve("history.txt"))).isEqualTo(2);
        assertThat(run(cli, "csv", directory.resolve("history.csv"), "--from", "2026-02-01", "--to", "2026-01-31"))
                .isEqualTo(2);
    }

    @Test
    void writesEmptyJsonExportsWithoutReplacingAnExistingFile() throws IOException {
        var cli = cli((account, from, to) -> List.of());
        var output = directory.resolve("history.JSON");
        assertThat(run(cli, "JSON", output)).isZero();
        assertThat(Files.readString(output)).isEqualTo("[]");
        assertThat(run(cli, "json", output)).isEqualTo(2);
        assertThat(Files.readString(output)).isEqualTo("[]");
    }

    @Test
    void rejectsOversizedExportsWithoutWritingAFile() {
        var cli = cli((account, from, to) -> Collections.nCopies(10_001, null));
        var output = directory.resolve("history.csv");
        assertThat(run(cli, "csv", output, "--from", "2026-01-01")).isEqualTo(2);
        assertThat(errors.toString()).contains("Narrow the date range");
        assertThat(output).doesNotExist();
    }

    @Test
    void writesEmptyExportsAndRedactsFileErrors() throws IOException {
        var cli = cli((account, from, to) -> List.of());
        var output = directory.resolve("history.csv");
        assertThat(run(cli, "csv", output, "--to", "2026-01-31")).isZero();
        assertThat(Files.readAllLines(output))
                .containsExactly("id,account_id,date,kind,category_id,amount,currency,description");
        assertThat(run(cli, "csv", output)).isEqualTo(2);
        assertThat(run(cli, "csv", directory.resolve("private-fixture").resolve("history.csv")))
                .isEqualTo(3);
        assertThat(errors.toString())
                .contains("already exists", "Could not create")
                .doesNotContain("private-fixture");
    }

    private CommandLine cli(ExportCliCommand.History history) {
        return CliErrors.configure(new CommandLine(new ExportCliCommand(history)))
                .setOut(new PrintWriter(new StringWriter()))
                .setErr(new PrintWriter(errors));
    }

    private static int run(CommandLine cli, String format, Path path, String... extra) {
        var arguments = new ArrayList<>(List.of("--format", format, "--account", "Cash", "--output", path.toString()));
        arguments.addAll(List.of(extra));
        return cli.execute(arguments.toArray(String[]::new));
    }
}
