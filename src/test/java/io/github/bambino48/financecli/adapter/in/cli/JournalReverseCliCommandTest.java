package io.github.bambino48.financecli.adapter.in.cli;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.bambino48.financecli.adapter.out.persistence.QueryJdbcStub;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import picocli.CommandLine;

class JournalReverseCliCommandTest {
    private static final UUID ID = new UUID(0, 1);
    private final StringWriter output = new StringWriter();
    private final StringWriter errors = new StringWriter();

    @Test
    void recordsACompensatingTransfer() {
        var row = new java.util.HashMap<String, Object>(Map.of(
                "origin",
                "TRANSFER",
                "id",
                ID,
                "account_id",
                new UUID(0, 2),
                "counterpart_id",
                new UUID(0, 3),
                "currency_code",
                "XOF",
                "currency_fraction_digits",
                0,
                "amount_minor",
                25L,
                "occurred_on",
                LocalDate.of(2028, 2, 29),
                "recorded_at",
                Timestamp.from(Instant.EPOCH)));
        row.put("credited_amount_minor", 25L);
        row.put("credited_currency_code", "XOF");
        row.put("credited_fraction_digits", 0);
        assertThat(execute(QueryJdbcStub.returning(row), "Duplicate")).isZero();
        assertThat(UUID.fromString(output.toString().strip())).isNotNull();
    }

    @Test
    void handlesInvalidReasonMissingOperationAndStorageFailure() {
        assertThat(execute(QueryJdbcStub.failing(), " ")).isEqualTo(2);
        assertThat(execute(QueryJdbcStub.returning(), "Duplicate")).isEqualTo(1);
        assertThat(execute(QueryJdbcStub.failing(), "Duplicate")).isEqualTo(3);
        assertThat(errors.toString())
                .contains("requires a reason", "Original operation not found", "Storage operation failed")
                .doesNotContain("synthetic query failure");
        assertThat(output.toString()).isEmpty();
    }

    private int execute(DataSource source, String reason) {
        return CliErrors.configure(new CommandLine(new JournalReverseCliCommand(() -> source)))
                .setOut(new PrintWriter(output))
                .setErr(new PrintWriter(errors))
                .execute("--origin", "TRANSFER", "--id", ID.toString(), "--reason", reason);
    }
}
