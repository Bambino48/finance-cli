package io.github.bambino48.financecli.adapter.in.cli;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.bambino48.financecli.adapter.out.persistence.QueryJdbcStub;
import io.github.bambino48.financecli.bootstrap.PostgreSqlComposition;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import picocli.CommandLine;

class AccountCommandsTest {
    @Test
    void invalidDatabasePortIsATechnicalFailure() {
        var action = new AccountCommands.ListPage();
        for (String port : java.util.List.of("not-a-port", "0", "65536")) {
            action.connection = () -> PostgreSqlComposition.dataSource(Map.of(
                    "FINANCECLI_DB_NAME",
                    "finance",
                    "FINANCECLI_DB_USER",
                    "user",
                    "FINANCECLI_DB_PASSWORD",
                    "fixture",
                    "FINANCECLI_DB_PORT",
                    port));
            assertThat(cli(action).execute()).isEqualTo(3);
        }
        assertThat(errors.toString()).contains("FINANCECLI_DB_PORT").doesNotContain("not-a-port");
    }

    private static final UUID ID = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final Map<String, Object> CASH = Map.of(
            "id",
            ID,
            "display_name",
            "Cash",
            "balance_minor",
            123L,
            "version",
            0L,
            "currency_code",
            "XOF",
            "currency_fraction_digits",
            0);
    private final StringWriter output = new StringWriter();
    private final StringWriter errors = new StringWriter();

    @Test
    void createsAnAccountWithZeroBalance() {
        var action = new AccountCommands.Create();
        action.connection = QueryJdbcStub::returning;
        assertThat(cli(action).execute("--name", "Cash")).isZero();
        assertThat(output.toString()).contains("Cash\t0 XOF");
    }

    @Test
    void listsBalancesAndReadsOneByName() {
        var list = new AccountCommands.ListPage();
        list.connection = () -> QueryJdbcStub.returning(CASH);
        assertThat(cli(list).execute("--offset", "0", "--limit", "1")).isZero();
        assertThat(output.toString()).contains(ID + "\tCash\t123 XOF");

        var balance = new AccountCommands.Balance();
        balance.connection = () -> QueryJdbcStub.returning(CASH);
        output.getBuffer().setLength(0);
        assertThat(cli(balance).execute("--name", "cash")).isZero();
        assertThat(output.toString().strip()).isEqualTo("123 XOF");
    }

    @Test
    void rejectsInvalidInputAndReportsMissingAccountsAndStorageFailures() {
        var list = new AccountCommands.ListPage();
        list.connection = () -> PostgreSqlComposition.dataSource(Map.of());
        assertThat(cli(list).execute("--limit", "0")).isEqualTo(2);
        assertThat(cli(list).execute()).isEqualTo(3);
        assertThat(errors.toString()).contains("Invalid arguments", "Configure FINANCECLI_DB_NAME");

        var balance = new AccountCommands.Balance();
        balance.connection = QueryJdbcStub::returning;
        assertThat(cli(balance).execute("--name", "missing")).isEqualTo(1);
        balance.connection = QueryJdbcStub::failing;
        assertThat(cli(balance).execute("--name", "missing")).isEqualTo(3);
        assertThat(errors.toString())
                .contains("Account not found", "Storage operation failed")
                .doesNotContain("synthetic query failure");
    }

    @Test
    void configuresBoundedLocalConnections() {
        var source = PostgreSqlComposition.dataSource(Map.of(
                "FINANCECLI_DB_NAME",
                "finance",
                "FINANCECLI_DB_USER",
                "user",
                "FINANCECLI_DB_PASSWORD",
                "fixture",
                "FINANCECLI_DB_PORT",
                "5433"));
        assertThat(source.getServerNames()).containsExactly("127.0.0.1");
        assertThat(source.getPortNumbers()).containsExactly(5433);
        assertThat(source.getCurrentSchema()).isEqualTo("financecli");
        assertThat(source.getConnectTimeout()).isEqualTo(5);
    }

    @Test
    void ignoresUnsupportedConnectionOverrides() {
        var source = PostgreSqlComposition.dataSource(Map.of(
                "FINANCECLI_DB_NAME", "finance",
                "FINANCECLI_DB_USER", "fixture-user",
                "FINANCECLI_DB_PASSWORD", "synthetic-fixture",
                "FINANCECLI_DB_HOST", "example.invalid",
                "FINANCECLI_DB_URL", "jdbc:postgresql://example.invalid/other",
                "FINANCECLI_DB_SCHEMA", "other"));

        assertThat(source.getServerNames()).containsExactly("127.0.0.1");
        assertThat(source.getPortNumbers()).containsExactly(5432);
        assertThat(source.getDatabaseName()).isEqualTo("finance");
        assertThat(source.getCurrentSchema()).isEqualTo("financecli");
        assertThat(source.getSocketTimeout()).isEqualTo(10);
        assertThat(source.getOptions()).isEqualTo("-c statement_timeout=5000 -c lock_timeout=3000");
    }

    private CommandLine cli(AccountCommands.Action action) {
        return CliErrors.configure(new CommandLine(action))
                .setOut(new PrintWriter(output))
                .setErr(new PrintWriter(errors));
    }
}
