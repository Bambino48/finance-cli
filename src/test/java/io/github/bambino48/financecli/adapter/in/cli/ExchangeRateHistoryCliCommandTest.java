package io.github.bambino48.financecli.adapter.in.cli;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.bambino48.financecli.adapter.out.persistence.QueryJdbcStub;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import picocli.CommandLine;

class ExchangeRateHistoryCliCommandTest {
    private final StringWriter output = new StringWriter();
    private final StringWriter errors = new StringWriter();

    @Test
    void printsExactRateAndReversalLink() {
        var transfer = new UUID(0, 1);
        var reversal = new UUID(0, 2);
        var source = QueryJdbcStub.returning(Map.of(
                "transfer_id",
                transfer,
                "occurred_on",
                LocalDate.of(2028, 2, 29),
                "recorded_at",
                Timestamp.from(Instant.parse("2028-02-29T10:00:00Z")),
                "exchange_rate",
                new BigDecimal("600.123456789000"),
                "rounding_mode",
                "HALF_EVEN",
                "reversal_id",
                reversal));
        assertThat(command(source).execute("--from", "eur", "--to", "XOF")).isZero();
        assertThat(output.toString().lines())
                .containsExactly(
                        "Transfer ID\tDate\tRecorded at\tFrom\tTo\tRate\tRounding\tReversal ID",
                        transfer + "\t2028-02-29\t2028-02-29T10:00:00Z\tEUR\tXOF\t600.123456789000\tHALF_EVEN\t"
                                + reversal);
        assertThat(errors.toString()).isEmpty();
    }

    @Test
    void validatesFiltersAndRedactsStorageFailures() {
        var source = QueryJdbcStub.failing();
        assertThat(command(source).execute("--from", "EUR", "--to", "EUR")).isEqualTo(2);
        assertThat(command(source)
                        .execute("--from", "EUR", "--to", "XOF", "--since", "2028-03-01", "--until", "2028-02-29"))
                .isEqualTo(2);
        assertThat(command(source).execute("--from", "EUR", "--to", "XOF", "--offset", "-1"))
                .isEqualTo(2);
        assertThat(command(source).execute("--from", "EUR", "--to", "XOF", "--limit", "0"))
                .isEqualTo(2);
        assertThat(command(source).execute("--from", "EUR", "--to", "XOF", "--limit", "201"))
                .isEqualTo(2);
        assertThat(command(source).execute("--from", "EUR", "--to", "XOF", "--since", "2028-02-29"))
                .isEqualTo(3);
        assertThat(command(QueryJdbcStub.returning())
                        .execute("--from", "EUR", "--to", "XOF", "--since", "2028-02-29", "--until", "2028-02-29"))
                .isZero();
        assertThat(errors.toString())
                .contains("distinct", "start date", "nonnegative offset", "Storage operation failed")
                .doesNotContain("synthetic query failure");
        assertThat(output.toString().lines()).hasSize(1);
    }

    private CommandLine command(DataSource source) {
        return CliErrors.configure(new CommandLine(new ExchangeRateHistoryCliCommand(() -> source)))
                .setOut(new PrintWriter(output))
                .setErr(new PrintWriter(errors));
    }
}
