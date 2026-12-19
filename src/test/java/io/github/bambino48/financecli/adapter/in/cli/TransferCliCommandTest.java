package io.github.bambino48.financecli.adapter.in.cli;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.bambino48.financecli.adapter.out.persistence.QueryJdbcStub;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.Clock;
import java.util.ArrayDeque;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.postgresql.ds.PGSimpleDataSource;
import picocli.CommandLine;

class TransferCliCommandTest {
    private final StringWriter output = new StringWriter();
    private final StringWriter errors = new StringWriter();

    @Test
    void transfersThroughTheApplicationServiceAndPrintsTheIdentifier() {
        assertThat(execute(fixtures(2, "XOF", 0), "50")).isZero();
        assertThat(UUID.fromString(output.toString().strip())).isNotNull();
        assertThat(errors.toString()).isEmpty();
    }

    @Test
    void reportsBusinessRejectionsAndOptimisticConflicts() {
        assertThat(execute(fixtures(1, "XOF", 0), "50")).isEqualTo(2);
        assertThat(execute(fixtures(2, "EUR", 0), "50")).isEqualTo(2);
        assertThat(execute(fixtures(2, "XOF", 0), "101")).isEqualTo(1);
        assertThat(execute(fixtures(2, "XOF", 1), "50")).isEqualTo(1);
        assertThat(errors.toString())
                .contains(
                        "different accounts",
                        "match the selected account",
                        "Insufficient funds",
                        "changed concurrently");
        assertThat(output.toString()).isEmpty();
    }

    @Test
    void reportsMissingAccountsInvalidAmountsAndRedactedStorageFailures() {
        assertThat(execute(QueryJdbcStub.returning(), "50")).isEqualTo(1);
        assertThat(execute(QueryJdbcStub.failing(), "1e2")).isEqualTo(2);
        assertThat(execute(QueryJdbcStub.failing(), "50")).isEqualTo(3);
        assertThat(errors.toString())
                .contains("Account not found", "Invalid arguments", "Storage operation failed")
                .doesNotContain("synthetic query failure");
    }

    private int execute(DataSource dataSource, String amount) {
        return CliErrors.configure(new CommandLine(new TransferCliCommand(() -> dataSource, Clock.systemUTC())))
                .setOut(new PrintWriter(output))
                .setErr(new PrintWriter(errors))
                .execute("--from", "Cash", "--to", "Wallet", "--amount", amount, "--currency", "XOF");
    }

    private static DataSource fixtures(long destinationId, String destinationCurrency, long lockedVersion) {
        DataSource source = QueryJdbcStub.returning(account(1, "XOF", 0));
        DataSource destination = QueryJdbcStub.returning(account(destinationId, destinationCurrency, 0));
        var connections = new ArrayDeque<>(List.of(
                source, destination, source, destination, QueryJdbcStub.returning(account(1, "XOF", lockedVersion))));
        return new PGSimpleDataSource() {
            @Override
            public Connection getConnection() throws SQLException {
                return connections.removeFirst().getConnection();
            }
        };
    }

    private static Map<String, Object> account(long id, String currency, long version) {
        return Map.of(
                "id",
                new UUID(0, id),
                "display_name",
                "Fixture",
                "balance_minor",
                100L,
                "currency_code",
                currency,
                "currency_fraction_digits",
                java.util.Currency.getInstance(currency).getDefaultFractionDigits(),
                "version",
                version);
    }
}
