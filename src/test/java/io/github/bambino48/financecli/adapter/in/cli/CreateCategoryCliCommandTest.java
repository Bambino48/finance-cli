package io.github.bambino48.financecli.adapter.in.cli;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.bambino48.financecli.application.exception.CategoryAlreadyExistsException;
import io.github.bambino48.financecli.domain.model.Category;
import io.github.bambino48.financecli.domain.model.CategoryId;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import picocli.CommandLine;

class CreateCategoryCliCommandTest {
    private final StringWriter output = new StringWriter();
    private final StringWriter errors = new StringWriter();

    @Test
    void passesTheNormalizedInputToTheServiceAndPrintsTheCreatedCategory() {
        var id = new CategoryId(UUID.fromString("00000000-0000-0000-0000-000000000001"));
        var cli = cli(new CreateCategoryCliCommand(() -> command -> new Category(id, command.name(), command.type())));
        assertThat(cli.execute("--name", " Transport ", "--type", "EXPENSE")).isZero();
        assertThat(output.toString().strip()).isEqualTo(id.value() + "\tTransport\tEXPENSE");
    }

    @Test
    void validatesBeforeLoadingStorageAndMapsDuplicateAndTechnicalFailures() {
        var duplicate = cli(new CreateCategoryCliCommand(() -> command -> {
            throw new CategoryAlreadyExistsException();
        }));
        assertThat(duplicate.execute("--name", " ", "--type", "INCOME")).isEqualTo(2);
        assertThat(duplicate.execute("--name", "Transport", "--type", "INCOME")).isEqualTo(1);
        var unavailable = cli(new CreateCategoryCliCommand(() -> {
            throw new IllegalStateException("synthetic sensitive detail");
        }));
        assertThat(unavailable.execute("--name", "Transport", "--type", "INCOME"))
                .isEqualTo(3);
        assertThat(errors.toString())
                .contains("Invalid arguments", "already exists", "failed unexpectedly")
                .doesNotContain("synthetic sensitive detail");
        assertThat(output.toString()).isEmpty();
    }

    private CommandLine cli(CreateCategoryCliCommand command) {
        return CliErrors.configure(new CommandLine(command))
                .setOut(new PrintWriter(output))
                .setErr(new PrintWriter(errors));
    }
}
