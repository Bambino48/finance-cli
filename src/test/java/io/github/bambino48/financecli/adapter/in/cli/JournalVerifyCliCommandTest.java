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

class JournalVerifyCliCommandTest {
    @Test
    void reportsExactTotalsByCurrencyWithoutOverflow() {
        var output = new StringWriter();
        var source = QueryJdbcStub.returning(
                row("XOF", 0, 25), row("KWD", 3, Long.MAX_VALUE), row("KWD", 3, Long.MAX_VALUE));
        var command = new CommandLine(new JournalVerifyCliCommand(() -> source)).setOut(new PrintWriter(output));

        assertThat(command.execute("--limit", "3")).isZero();
        assertThat(output.toString().lines())
                .containsExactly(
                        "Operations verified: 3",
                        "Currency\tDebits\tCredits\tDifference",
                        "KWD\t18446744073709551.614\t18446744073709551.614\t0.000",
                        "XOF\t25\t25\t0");
    }

    private static Map<String, Object> row(String code, int scale, long minor) {
        var row = new HashMap<String, Object>();
        row.put("origin", "TRANSFER");
        row.put("id", UUID.randomUUID());
        row.put("account_id", new UUID(0, 1));
        row.put("counterpart_id", new UUID(0, 2));
        row.put("currency_code", code);
        row.put("currency_fraction_digits", scale);
        row.put("amount_minor", minor);
        row.put("credited_amount_minor", minor);
        row.put("credited_currency_code", code);
        row.put("credited_fraction_digits", scale);
        row.put("occurred_on", LocalDate.of(2028, 2, 29));
        row.put("recorded_at", Timestamp.from(Instant.EPOCH));
        return row;
    }
}
