package io.github.bambino48.financecli.adapter.in.cli;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.bambino48.financecli.adapter.out.persistence.QueryJdbcStub;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import picocli.CommandLine;

class JournalListCliCommandTest {
    @Test
    void rendersIncomeAndCrossCurrencyReversalWithTheirAccountingSides() {
        var income = row("EXTERNAL");
        income.put("transaction_kind", "INCOME");
        var transfer = row("TRANSFER");
        transfer.put("credited_amount_minor", 500L);
        transfer.put("credited_currency_code", "XOF");
        transfer.put("credited_fraction_digits", 0);
        var original = new UUID(0, 9);
        transfer.put("reverses_id", original);

        var output = new StringWriter();
        var errors = new StringWriter();
        var source = QueryJdbcStub.returning(income, transfer);
        var command = CliErrors.configure(new CommandLine(new JournalListCliCommand(() -> source)))
                .setOut(new PrintWriter(output))
                .setErr(new PrintWriter(errors));
        assertThat(command.execute("--limit", "2")).isZero();
        assertThat(errors.toString()).isEmpty();
        assertThat(output.toString().lines()).hasSize(7);
        assertThat(output.toString())
                .contains(
                        "\tDEBIT\tASSET\t" + new UUID(0, 2) + "\tKWD\t1.125\t-",
                        "\tCREDIT\tINCOME\t" + new UUID(0, 3) + "\tKWD\t1.125\t-",
                        "\tCREDIT\tCURRENCY_CLEARING\t-\tKWD\t1.125\t" + original,
                        "\tDEBIT\tCURRENCY_CLEARING\t-\tXOF\t500\t" + original);
    }

    private static Map<String, Object> row(String origin) {
        var row = new HashMap<String, Object>();
        row.put("origin", origin);
        row.put("id", new UUID(0, 1));
        row.put("account_id", new UUID(0, 2));
        row.put("counterpart_id", new UUID(0, 3));
        row.put("currency_code", "KWD");
        row.put("currency_fraction_digits", 3);
        row.put("amount_minor", 1125L);
        row.put("occurred_on", LocalDate.of(2026, 1, 1));
        row.put("recorded_at", Timestamp.from(Instant.EPOCH));
        return row;
    }
}
