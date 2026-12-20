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

class SavingsCommandsTest {
    private static final UUID ID = new UUID(0, 31);
    private static final LocalDate DATE = LocalDate.of(2028, 2, 29);
    private final StringWriter output = new StringWriter();
    private final StringWriter errors = new StringWriter();

    @Test
    void createsGoalsAndRecordsContributionsUsingTheGoalCurrency() {
        assertThat(cli(new SavingsCommands.Create(), source())
                        .execute("--name", "Laptop", "--target", "5.125", "--currency", "KWD"))
                .isZero();
        var contribute = cli(new SavingsCommands.Contribute(), source());
        assertThat(contribute.execute("--goal", ID.toString(), "--amount", "1.125"))
                .isZero();
        assertThat(contribute.execute("--goal", ID.toString(), "--amount", "1.125", "--date", DATE.toString()))
                .isZero();
        assertThat(output.toString().lines())
                .hasSize(3)
                .allSatisfy(line -> assertThat(UUID.fromString(line)).isNotNull());
    }

    @Test
    void printsExactProgressAboveBigintAndDatedHistory() {
        assertThat(cli(new SavingsCommands.Status(), source()).execute()).isZero();
        assertThat(cli(new SavingsCommands.Contributions(), source()).execute("--goal", ID.toString()))
                .isZero();
        assertThat(output.toString())
                .contains("18446744073709551.614\t0.000")
                .contains(ID + "\t2028-02-29\tKWD\t1.125");
    }

    @Test
    void rejectsUnknownGoalsAndInvalidArgumentsAndRedactsStorageFailures() {
        var contribute = cli(new SavingsCommands.Contribute(), QueryJdbcStub.returning());
        assertThat(contribute.execute("--goal", ID.toString(), "--amount", "1")).isEqualTo(1);
        assertThat(contribute.execute("--goal", ID.toString(), "--amount", "1", "--date", "0000-02-01"))
                .isEqualTo(2);
        assertThat(contribute.execute("--goal", ID.toString(), "--amount", "1", "--date", "+10000-02-01"))
                .isEqualTo(2);
        var create = cli(new SavingsCommands.Create(), QueryJdbcStub.failing());
        assertThat(create.execute("--name", "Laptop", "--target", "9223372036854775808"))
                .isEqualTo(2);
        assertThat(create.execute("--name", "Laptop", "--target", "100")).isEqualTo(3);
        var status = cli(new SavingsCommands.Status(), QueryJdbcStub.failing());
        assertThat(status.execute("--limit", "201")).isEqualTo(2);
        assertThat(status.execute("--limit", "0")).isEqualTo(2);
        assertThat(status.execute("--offset", "-1")).isEqualTo(2);
        assertThat(errors.toString())
                .contains("Savings goal not found", "exceeds storage capacity", "Storage operation failed")
                .doesNotContain("synthetic query failure");
    }

    private CommandLine cli(SavingsCommands.Action action, DataSource source) {
        action.connection = () -> source;
        return CliErrors.configure(new CommandLine(action))
                .setOut(new PrintWriter(output))
                .setErr(new PrintWriter(errors));
    }

    private static DataSource source() {
        return QueryJdbcStub.returning(Map.of(
                "id",
                ID,
                "display_name",
                "Laptop",
                "target_minor",
                5125L,
                "amount_minor",
                1125L,
                "currency_code",
                "KWD",
                "currency_fraction_digits",
                3,
                "collected_minor",
                new BigDecimal("18446744073709551614"),
                "occurred_on",
                DATE));
    }
}
