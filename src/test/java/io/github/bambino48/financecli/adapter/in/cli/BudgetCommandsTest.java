package io.github.bambino48.financecli.adapter.in.cli;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.bambino48.financecli.adapter.out.persistence.QueryJdbcStub;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import picocli.CommandLine;

class BudgetCommandsTest {
    private static final UUID ID = new UUID(0, 1);
    private static final UUID CATEGORY_ID = new UUID(0, 2);
    private final StringWriter output = new StringWriter();
    private final StringWriter errors = new StringWriter();

    @Test
    void createsAMonthlyBudgetAndRejectsAmountsThatCannotBeStored() {
        var source = QueryJdbcStub.returning(
                Map.of("id", CATEGORY_ID, "display_name", "Transport", "category_type", "EXPENSE"));
        var command = cli(new BudgetCommands.Create(), source);
        assertThat(command.execute("--category", "Transport", "--amount", "50000", "--period", "monthly"))
                .isZero();
        assertThat(UUID.fromString(output.toString().strip())).isNotNull();
        assertThat(command.execute("--category", "Transport", "--amount", "9223372036854775808", "--month", "2028-02"))
                .isEqualTo(2);
        assertThat(errors.toString()).contains("exceeds storage capacity");
    }

    @Test
    void rejectsInvalidOptionsBeforeReadingTheDatabase() {
        var source = QueryJdbcStub.failing();
        var create = cli(new BudgetCommands.Create(), source);
        assertThat(create.execute("--category", "Transport", "--amount", "2", "--period", "weekly"))
                .isEqualTo(2);
        assertThat(create.execute("--category", "Transport", "--amount", "2", "--month", "0000-02"))
                .isEqualTo(2);
        assertThat(create.execute("--category", "Transport", "--amount", "2", "--month", "+10000-02"))
                .isEqualTo(2);
        var list = cli(new BudgetCommands.ListPage(), source);
        assertThat(list.execute("--offset", "-1")).isEqualTo(2);
        assertThat(list.execute("--limit", "0")).isEqualTo(2);
        assertThat(list.execute("--limit", "201")).isEqualTo(2);
        assertThat(list.execute()).isEqualTo(3);
        assertThat(errors.toString()).contains("Storage operation failed").doesNotContain("synthetic query failure");
    }

    @Test
    void printsExactSpendingAndOverspendingForThePersistedPeriod() {
        var source = QueryJdbcStub.returning(Map.of(
                "id",
                ID,
                "category_id",
                CATEGORY_ID,
                "display_name",
                "Transport",
                "currency_code",
                "KWD",
                "currency_fraction_digits",
                3,
                "limit_minor",
                1125L,
                "starts_on",
                LocalDate.of(2028, 2, 1),
                "ends_on",
                LocalDate.of(2028, 2, 29),
                "total_minor",
                new BigDecimal("1126")));
        assertThat(cli(new BudgetCommands.ListPage(), source).execute()).isZero();
        assertThat(cli(new BudgetCommands.Status(), source).execute()).isZero();
        assertThat(output.toString().lines())
                .contains(
                        ID + "\tTransport\t2028-02-01\t2028-02-29\tKWD\t1.125",
                        ID + "\tTransport\t2028-02-01\t2028-02-29\tKWD\t1.125\t1.126\t0.001");
    }

    private CommandLine cli(BudgetCommands.Action action, DataSource source) {
        action.connection = () -> source;
        return CliErrors.configure(new CommandLine(action))
                .setOut(new PrintWriter(output))
                .setErr(new PrintWriter(errors));
    }
}
