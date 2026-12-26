package io.github.bambino48.financecli.adapter.in.cli;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.bambino48.financecli.adapter.out.persistence.QueryJdbcStub;
import io.github.bambino48.financecli.bootstrap.PostgreSqlComposition;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.util.Map;
import java.util.UUID;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import picocli.CommandLine;

class ImportCsvCliCommandTest {
    @TempDir
    Path directory;

    private final StringWriter output = new StringWriter();
    private final StringWriter errors = new StringWriter();

    @Test
    void commitsAValidatedIncomeBatch() throws IOException {
        var source = QueryJdbcStub.returning(Map.of(
                "id",
                new UUID(0, 1),
                "display_name",
                "Salary",
                "category_type",
                "INCOME",
                "currency_code",
                "XOF",
                "currency_fraction_digits",
                0,
                "balance_minor",
                0L,
                "version",
                0L));
        assertThat(run(
                        source,
                        "kind,category,amount,currency,date,description\n" + "INCOME,Salary,100,XOF,2028-02-29,Pay\n"))
                .isZero();
        assertThat(output.toString()).contains("Imported transactions: 1");
        assertThat(errors.toString()).isEmpty();
    }

    @Test
    void commitsAnExpenseAgainstTheSelectedAccount() throws IOException {
        var source = QueryJdbcStub.returning(Map.of(
                "id",
                new UUID(0, 1),
                "display_name",
                "Food",
                "category_type",
                "EXPENSE",
                "currency_code",
                "XOF",
                "currency_fraction_digits",
                0,
                "balance_minor",
                100L,
                "version",
                0L));
        assertThat(run(
                        source,
                        "kind,category,amount,currency,date,description\n" + "EXPENSE,Food,25,XOF,2028-02-29,Lunch\n"))
                .isZero();
        assertThat(output.toString()).contains("Imported transactions: 1");
    }

    @Test
    void rejectsMalformedInputBeforeAccessingStorage() throws IOException {
        assertThat(run(QueryJdbcStub.failing(), "private-marker\n")).isEqualTo(2);
        assertThat(errors.toString()).contains("Expected CSV header").doesNotContain("private-marker");
    }

    private int run(DataSource source, String content) throws IOException {
        var file = Files.writeString(directory.resolve("input.csv"), content);
        return CliErrors.configure(new CommandLine(new ImportCsvCliCommand(
                        () -> PostgreSqlComposition.importTransactions(source, Clock.systemUTC()))))
                .setOut(new PrintWriter(output))
                .setErr(new PrintWriter(errors))
                .execute("--file", file.toString(), "--account", "Cash");
    }
}
