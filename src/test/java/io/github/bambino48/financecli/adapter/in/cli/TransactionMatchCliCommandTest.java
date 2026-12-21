package io.github.bambino48.financecli.adapter.in.cli;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.bambino48.financecli.adapter.out.persistence.QueryJdbcStub;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.UUID;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import picocli.CommandLine;

class TransactionMatchCliCommandTest {
    private static final UUID ID = new UUID(0, 10);
    private static final String CSV =
            "kind,category,amount,currency,date,description\n" + "INCOME,Salary,100,XOF,2028-02-29,Pay\n";

    @TempDir
    Path directory;

    private final StringWriter output = new StringWriter();
    private final StringWriter errors = new StringWriter();

    @Test
    void printsUniqueCandidateAndReturnsSuccess() throws IOException {
        assertThat(run(QueryJdbcStub.returning(row(1, 1)), CSV)).isZero();
        assertThat(output.toString()).contains("2\tMATCHED\t" + ID);
    }

    @Test
    void withholdsCandidateIdentifiersWhenMissingOrAmbiguous() throws IOException {
        var source = QueryJdbcStub.returning(row(0, 1), row(2, 1), row(1, 2));
        assertThat(run(source, CSV)).isEqualTo(1);
        assertThat(output.toString())
                .contains("2\tUNMATCHED\t-", "2\tAMBIGUOUS\t-")
                .doesNotContain(ID.toString());
    }

    @Test
    void rejectsInvalidCsvAndMissingAccountsWithoutEchoingInput() throws IOException {
        assertThat(run(QueryJdbcStub.failing(), "private-marker")).isEqualTo(2);
        assertThat(run(QueryJdbcStub.returning(), CSV)).isEqualTo(1);
        assertThat(errors.toString())
                .contains("Expected CSV header", "Account not found")
                .doesNotContain("private-marker");
    }

    private int run(DataSource source, String text) throws IOException {
        var file = Files.writeString(directory.resolve("statement.csv"), text);
        return CliErrors.configure(new CommandLine(new TransactionMatchCliCommand(() -> source)))
                .setOut(new PrintWriter(output))
                .setErr(new PrintWriter(errors))
                .execute("--account", "Cash", "--file", file.toString());
    }

    private static Map<String, Object> row(int candidates, long repeats) {
        return Map.of(
                "id",
                ID,
                "display_name",
                "Cash",
                "currency_code",
                "XOF",
                "currency_fraction_digits",
                0,
                "balance_minor",
                100L,
                "version",
                0L,
                "candidate",
                ID,
                "repetitions",
                repeats,
                "matches",
                candidates,
                "record_no",
                2L);
    }
}
