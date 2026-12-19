package io.github.bambino48.financecli.adapter.in.cli;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.bambino48.financecli.adapter.out.persistence.QueryJdbcStub;
import io.github.bambino48.financecli.domain.model.TransactionKind;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import picocli.CommandLine;

class RecordTransactionCliCommandTest {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-01-31T10:15:00Z"), ZoneOffset.UTC);
    private final StringWriter output = new StringWriter();
    private final StringWriter errors = new StringWriter();

    @Test
    void dispatchesIncomeAndExpenseThroughTheApplicationService() {
        for (TransactionKind kind : TransactionKind.values()) {
            assertThat(run(cli(kind, () -> fixture(kind, 0)), "100", "XOF")).isZero();
        }
        assertThat(output.toString().lines().map(UUID::fromString).toList()).hasSize(2);
        assertThat(errors.toString()).isEmpty();
    }

    @Test
    void rejectsInvalidAmountsBeforeOpeningStorage() {
        var command = cli(TransactionKind.INCOME, () -> {
            throw new AssertionError("Invalid data must not reach storage");
        });
        assertThat(run(command, "1e3", "XOF")).isEqualTo(2);
        assertThat(run(command, "0", "XOF")).isEqualTo(2);
        assertThat(run(command, "1.1", "XOF")).isEqualTo(2);
    }

    @Test
    void handlesAccountCurrencyFundsConcurrencyAndStorageErrors() {
        assertThat(run(cli(TransactionKind.EXPENSE, QueryJdbcStub::returning), "100", "XOF"))
                .isEqualTo(1);
        assertThat(run(cli(TransactionKind.EXPENSE, () -> fixture(TransactionKind.EXPENSE, 0)), "100", "EUR"))
                .isEqualTo(2);
        assertThat(run(cli(TransactionKind.EXPENSE, () -> fixture(TransactionKind.EXPENSE, 0)), "101", "XOF"))
                .isEqualTo(1);
        assertThat(run(cli(TransactionKind.INCOME, QueryJdbcStub::failing), "100", "XOF"))
                .isEqualTo(3);
        assertThat(errors.toString())
                .contains("Account not found", "Currency must match", "Insufficient funds", "Storage operation failed")
                .doesNotContain("synthetic query failure");
        assertThat(output.toString()).isEmpty();
    }

    private CommandLine cli(TransactionKind kind, Supplier<DataSource> connection) {
        return CliErrors.configure(new CommandLine(new RecordTransactionCliCommand(kind, connection, CLOCK)))
                .setOut(new PrintWriter(output))
                .setErr(new PrintWriter(errors));
    }

    private static DataSource fixture(TransactionKind kind, long version) {
        return QueryJdbcStub.returning(Map.of(
                "id",
                UUID.fromString("00000000-0000-0000-0000-000000000001"),
                "display_name",
                "Fixture",
                "balance_minor",
                100L,
                "currency_code",
                "XOF",
                "currency_fraction_digits",
                0,
                "category_type",
                kind.name(),
                "version",
                version));
    }

    private static int run(CommandLine command, String amount, String currency) {
        return command.execute(
                "--account", "Cash", "--category", "Fixture", "--amount", amount, "--currency", currency);
    }
}
